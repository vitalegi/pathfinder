<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import type { MediaSummaryDto } from '@/types/media'
import { useTagsStore } from '@/stores/tags'
import {
  ALBUM_NAME,
  ALBUM_NAMESPACE,
  EXIF_NAMESPACE,
  isAlbum,
  type ResolvedTag,
} from '@/utils/mediaInfo'
import {
  buildMetadataRequest,
  editableTags,
  findTagId,
  parseCoordinate,
  type EditableTag,
  type GpsDto,
  type UpdateMediaMetadataRequest,
} from '@/utils/metadataEdit'
import { toRomeLocalInput } from '@/utils/romeDateTime'

const props = defineProps<{
  open: boolean
  media: MediaSummaryDto
  tags: ResolvedTag[]
  /** Salvataggio in corso: il pulsante mostra il caricamento */
  saving?: boolean
}>()

const emit = defineEmits<{
  'update:open': [value: boolean]
  save: [request: UpdateMediaMetadataRequest]
}>()

const tagsStore = useTagsStore()

const takenAt = ref('')
const latitude = ref('')
const longitude = ref('')
const draftTags = ref<EditableTag[]>([])
const newAlbum = ref('')
const newNamespace = ref('')
const newName = ref('')
const newValue = ref('')

function reset() {
  takenAt.value = toRomeLocalInput(props.media.takenAt)
  latitude.value = props.media.gpsLatitude == null ? '' : String(props.media.gpsLatitude)
  longitude.value = props.media.gpsLongitude == null ? '' : String(props.media.gpsLongitude)
  draftTags.value = editableTags(props.tags)
  newAlbum.value = ''
  newNamespace.value = ''
  newName.value = ''
  newValue.value = ''
}

watch(
  () => [props.open, props.media.mediaId] as const,
  ([open]) => {
    if (open) reset()
  },
  { immediate: true },
)

const albumTags = computed(() =>
  draftTags.value.filter((t) => isAlbum({ ...t, tagId: t.tagId ?? '' })),
)
const otherTags = computed(() =>
  draftTags.value.filter((t) => !isAlbum({ ...t, tagId: t.tagId ?? '' })),
)

/** Posizione: entrambe vuote = nessuna; l'altitudine resta solo se le coordinate non cambiano. */
const gps = computed<{ valid: boolean; value: GpsDto | null }>(() => {
  if (!latitude.value.trim() && !longitude.value.trim()) return { valid: true, value: null }
  const lat = parseCoordinate(latitude.value, 90)
  const lon = parseCoordinate(longitude.value, 180)
  if (lat == null || lon == null) return { valid: false, value: null }
  const unchanged = lat === props.media.gpsLatitude && lon === props.media.gpsLongitude
  return {
    valid: true,
    value: { latitude: lat, longitude: lon, altitude: unchanged ? props.media.gpsAltitude : null },
  }
})

const request = computed(() =>
  gps.value.valid
    ? buildMetadataRequest({ takenAt: takenAt.value, gps: gps.value.value, tags: draftTags.value })
    : null,
)

function clearGps() {
  latitude.value = ''
  longitude.value = ''
}

function remove(tag: EditableTag) {
  draftTags.value = draftTags.value.filter((t) => t !== tag)
}

function addAlbum() {
  const value = newAlbum.value.trim()
  if (!value) return
  draftTags.value.push({
    tagId: findTagId(tagsStore.tagIndex, ALBUM_NAMESPACE, ALBUM_NAME),
    namespace: ALBUM_NAMESPACE,
    name: ALBUM_NAME,
    value,
  })
  newAlbum.value = ''
}

const canAddTag = computed(
  () =>
    !!newNamespace.value.trim() &&
    !!newName.value.trim() &&
    !!newValue.value.trim() &&
    newNamespace.value.trim().toUpperCase() !== EXIF_NAMESPACE,
)

function addTag() {
  if (!canAddTag.value) return
  const tagId = findTagId(tagsStore.tagIndex, newNamespace.value, newName.value)
  const info = tagId ? tagsStore.tagIndex.get(tagId) : undefined
  draftTags.value.push({
    tagId,
    namespace: info?.namespace ?? newNamespace.value.trim(),
    name: info?.name ?? newName.value.trim(),
    value: newValue.value.trim(),
  })
  newValue.value = ''
}

function save() {
  if (request.value) emit('save', request.value)
}

// Suggerimenti per gli input: valori e nomi già usati (EXIF escluso)
const editableNamespaces = computed(() =>
  tagsStore.namespaces.filter((ns) => ns.namespace !== EXIF_NAMESPACE),
)
const albumSuggestions = computed(
  () =>
    editableNamespaces.value
      .find((ns) => ns.namespace === ALBUM_NAMESPACE)
      ?.tags.find((t) => t.name === ALBUM_NAME)?.values ?? [],
)
const namespaceSuggestions = computed(() => editableNamespaces.value.map((ns) => ns.namespace))
const nameSuggestions = computed(() => {
  const ns = newNamespace.value.trim().toLowerCase()
  return editableNamespaces.value
    .filter((n) => !ns || n.namespace.toLowerCase() === ns)
    .flatMap((n) => n.tags.map((t) => t.name))
})
const valueSuggestions = computed(() => {
  const tagId = findTagId(tagsStore.tagIndex, newNamespace.value, newName.value)
  if (!tagId) return []
  return (
    editableNamespaces.value.flatMap((n) => n.tags).find((t) => t.tagId === tagId)?.values ?? []
  )
})
</script>

<template>
  <UModal
    :open="open"
    title="Modifica informazioni"
    :description="media.filename"
    @update:open="(value: boolean) => emit('update:open', value)"
  >
    <template #body>
      <form class="edit-form" @submit.prevent="save">
        <UFormField label="Data e ora di scatto" :error="takenAt ? undefined : 'Obbligatoria'">
          <UInput
            v-model="takenAt"
            type="datetime-local"
            step="1"
            data-test="taken-at"
            class="w-full"
          />
        </UFormField>

        <section class="block">
          <div class="block-head">
            <h3>Posizione</h3>
            <UButton
              data-test="clear-gps"
              label="Rimuovi"
              icon="i-lucide-map-pin-off"
              size="xs"
              color="neutral"
              variant="ghost"
              :disabled="!latitude && !longitude"
              @click="clearGps"
            />
          </div>
          <div class="row">
            <UFormField label="Latitudine" class="grow">
              <UInput
                v-model="latitude"
                inputmode="decimal"
                placeholder="45.4642"
                data-test="latitude"
              />
            </UFormField>
            <UFormField label="Longitudine" class="grow">
              <UInput
                v-model="longitude"
                inputmode="decimal"
                placeholder="9.19"
                data-test="longitude"
              />
            </UFormField>
          </div>
          <p v-if="!gps.valid" class="error">Coordinate non valide</p>
        </section>

        <section class="block">
          <h3>Album</h3>
          <ul v-if="albumTags.length" class="chips">
            <li v-for="tag in albumTags" :key="tag.value" class="chip">
              <span>{{ tag.value }}</span>
              <UButton
                data-test="remove-album"
                icon="i-lucide-x"
                size="xs"
                color="neutral"
                variant="link"
                :aria-label="`Togli l'album ${tag.value}`"
                @click="remove(tag)"
              />
            </li>
          </ul>
          <div class="row">
            <UInput
              v-model="newAlbum"
              placeholder="Aggiungi un album"
              list="edit-album-suggestions"
              data-test="new-album"
              class="grow"
              @keydown.enter.prevent="addAlbum"
            />
            <UButton
              data-test="add-album"
              icon="i-lucide-plus"
              color="neutral"
              variant="soft"
              aria-label="Aggiungi l'album"
              :disabled="!newAlbum.trim()"
              @click="addAlbum"
            />
          </div>
          <datalist id="edit-album-suggestions">
            <option v-for="value in albumSuggestions" :key="value" :value="value" />
          </datalist>
        </section>

        <section class="block">
          <h3>Altri tag</h3>
          <ul v-if="otherTags.length" class="tag-list">
            <li v-for="tag in otherTags" :key="`${tag.namespace}|${tag.name}|${tag.value}`">
              <span class="tag-label">{{ tag.namespace }} · {{ tag.name }}</span>
              <span class="tag-value">{{ tag.value }}</span>
              <UButton
                data-test="remove-tag"
                icon="i-lucide-x"
                size="xs"
                color="neutral"
                variant="ghost"
                :aria-label="`Togli ${tag.name} ${tag.value}`"
                @click="remove(tag)"
              />
            </li>
          </ul>
          <div class="new-tag">
            <UInput
              v-model="newNamespace"
              placeholder="Gruppo"
              list="edit-namespace-suggestions"
              data-test="new-tag-namespace"
            />
            <UInput
              v-model="newName"
              placeholder="Nome"
              list="edit-name-suggestions"
              data-test="new-tag-name"
            />
            <UInput
              v-model="newValue"
              placeholder="Valore"
              list="edit-value-suggestions"
              data-test="new-tag-value"
              @keydown.enter.prevent="addTag"
            />
            <UButton
              data-test="add-tag"
              icon="i-lucide-plus"
              color="neutral"
              variant="soft"
              aria-label="Aggiungi il tag"
              :disabled="!canAddTag"
              @click="addTag"
            />
          </div>
          <datalist id="edit-namespace-suggestions">
            <option v-for="value in namespaceSuggestions" :key="value" :value="value" />
          </datalist>
          <datalist id="edit-name-suggestions">
            <option v-for="value in nameSuggestions" :key="value" :value="value" />
          </datalist>
          <datalist id="edit-value-suggestions">
            <option v-for="value in valueSuggestions" :key="value" :value="value" />
          </datalist>
        </section>
      </form>
    </template>

    <template #footer>
      <div class="actions">
        <UButton
          data-test="cancel"
          label="Annulla"
          color="neutral"
          variant="ghost"
          @click="emit('update:open', false)"
        />
        <UButton
          data-test="save"
          label="Salva"
          :loading="saving"
          :disabled="!request"
          @click="save"
        />
      </div>
    </template>
  </UModal>
</template>

<style scoped>
.edit-form {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.block {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.block-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

h3 {
  margin: 0;
  font-size: 12px;
  font-weight: 600;
  letter-spacing: 0.06em;
  text-transform: uppercase;
  color: var(--ui-text-muted);
}

.row {
  display: flex;
  gap: 8px;
  align-items: flex-end;
}

.grow {
  flex: 1;
  min-width: 0;
}

.error {
  margin: 0;
  font-size: 13px;
  color: var(--ui-error);
}

.chips {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.chip {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  padding: 3px 4px 3px 12px;
  border-radius: 14px;
  border: 1px solid var(--ui-border-accented);
  font-size: 13px;
}

.tag-list {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.tag-list li {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 1fr) auto;
  align-items: center;
  gap: 8px;
  font-size: 14px;
}

.tag-label {
  color: var(--ui-text-muted);
  overflow-wrap: anywhere;
}

.tag-value {
  overflow-wrap: anywhere;
}

.new-tag {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr)) auto;
  gap: 8px;
}

.actions {
  display: flex;
  justify-content: flex-end;
  gap: 0.5rem;
  width: 100%;
}
</style>
