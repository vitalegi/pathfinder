<template>
  <UDrawer
    :open="visible"
    direction="top"
    title="Filtri"
    :ui="{ content: 'max-h-[80vh] pt-[env(safe-area-inset-top)]', body: 'overflow-y-auto' }"
    @update:open="(v: boolean) => emit('update:visible', v)"
  >
    <template #header>
      <div class="filter-header">
        <h3 class="filter-heading">Filtri</h3>
        <UButton
          icon="i-lucide-x"
          color="neutral"
          variant="ghost"
          aria-label="Chiudi filtri"
          @click="emit('update:visible', false)"
        />
      </div>
    </template>

    <template #body>
      <div class="filter-section">
        <h4 class="filter-title">Ordina per data</h4>
        <UTabs v-model="draftSortDir" :items="sortOptions" :content="false" size="sm" />
      </div>

      <div class="filter-section">
        <h4 class="filter-title">Data di scatto</h4>
        <div class="date-range">
          <UFormField label="Dal" class="date-field">
            <UInput
              v-model="draftTakenFrom"
              data-test="taken-from"
              type="date"
              :max="draftTakenTo || undefined"
              class="w-full"
            />
          </UFormField>
          <UFormField label="Al" class="date-field">
            <UInput
              v-model="draftTakenTo"
              data-test="taken-to"
              type="date"
              :min="draftTakenFrom || undefined"
              class="w-full"
            />
          </UFormField>
        </div>
        <p v-if="invalidRange" class="filter-error">La data di fine è prima della data di inizio</p>
      </div>

      <div v-if="canSocial" class="filter-section">
        <h4 class="filter-title">Social</h4>
        <UCheckbox
          v-if="!hideInteresting"
          v-model="draftInteresting"
          data-test="only-interesting"
          class="tag-value"
          label="Solo interessanti"
        />
        <div class="post-filter" role="group" aria-label="Post">
          <UButton
            v-for="option in postOptions"
            :key="option.label"
            :data-test="`post-${option.value ?? 'ALL'}`"
            :label="option.label"
            size="xs"
            :color="draftPost === option.value ? 'primary' : 'neutral'"
            :variant="draftPost === option.value ? 'solid' : 'outline'"
            :aria-pressed="draftPost === option.value"
            @click="draftPost = option.value"
          />
        </div>
      </div>

      <div v-if="draftArea" class="filter-section" data-test="area">
        <h4 class="filter-title">Posizione</h4>
        <div class="area-row">
          <span class="filter-hint">Area scelta sulla mappa</span>
          <UButton
            data-test="remove-area"
            label="Rimuovi"
            icon="i-lucide-x"
            size="xs"
            color="neutral"
            variant="outline"
            @click="draftArea = null"
          />
        </div>
      </div>

      <div class="filter-section">
        <h4 class="filter-title">Tipo di media</h4>
        <UCheckbox
          v-for="option in kindOptions"
          :key="option.value"
          class="tag-value"
          :label="option.label"
          :model-value="draftKind.includes(option.value)"
          @update:model-value="() => toggleKind(option.value)"
        />
      </div>

      <div class="filter-section">
        <h4 class="filter-title">Tag</h4>
        <p v-if="tagsStore.loading" class="filter-hint">Caricamento tag…</p>
        <p v-else-if="tagsStore.error" class="filter-hint">{{ tagsStore.error }}</p>
        <p v-else-if="tagsStore.namespaces.length === 0" class="filter-hint">
          Nessun tag disponibile
        </p>
        <UAccordion
          v-else
          v-model="activePanels"
          type="multiple"
          :items="namespaceItems"
          :ui="{ trigger: 'font-semibold' }"
        >
          <template #content="{ item }">
            <div v-for="tag in tagsOf(item.value)" :key="tag.tagId" class="tag-group">
              <div class="tag-name">{{ tag.name }}</div>
              <div class="tag-values">
                <UCheckbox
                  v-for="value in tag.values"
                  :key="value"
                  class="tag-value"
                  :label="value"
                  :model-value="isChecked(tag.tagId, value)"
                  @update:model-value="() => toggleValue(tag.tagId, value)"
                />
              </div>
            </div>
          </template>
        </UAccordion>
      </div>
    </template>

    <template #footer>
      <div class="filter-actions">
        <UButton
          data-test="reset"
          label="Azzera"
          color="neutral"
          variant="ghost"
          @click="resetDraft"
        />
        <UButton data-test="apply" label="Applica" :disabled="invalidRange" @click="applyFilters" />
      </div>
    </template>
  </UDrawer>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useTagsStore } from '@/stores/tags'
import type { TagDto } from '@/types/tags'
import type { FilterPayload, GeoArea, Kind, PostFilter, TagFilterDto } from '@/types/media'

const props = defineProps<{
  visible: boolean
  tagFilters: TagFilterDto[]
  sortDir: 'asc' | 'desc'
  kind: Kind[]
  takenFrom: string | null
  takenTo: string | null
  /** Solo i media "interessanti" per i social */
  interesting?: boolean
  /** Post per i social in cui compare il media */
  post?: PostFilter | null
  /** Con il permesso MANAGE_SOCIAL compare il filtro "Social" */
  canSocial?: boolean
  /** Nasconde "Solo interessanti" (sezione Social, dove lo sono tutti) */
  hideInteresting?: boolean
  /** Area scelta sulla mappa (si è aperto un gruppo): si può togliere */
  area?: GeoArea | null
}>()

const emit = defineEmits<{
  'update:visible': [value: boolean]
  apply: [payload: FilterPayload]
}>()

const tagsStore = useTagsStore()

const sortOptions = [
  { label: 'Più recenti prima', value: 'desc' },
  { label: 'Più vecchie prima', value: 'asc' },
]

const kindOptions: { label: string; value: Kind }[] = [
  { label: 'Foto', value: 'IMAGE' },
  { label: 'Video', value: 'VIDEO' },
]

const namespaceItems = computed(() =>
  tagsStore.namespaces.map((ns) => ({ label: ns.namespace, value: ns.namespace })),
)

function tagsOf(namespace: string | undefined): TagDto[] {
  return tagsStore.namespaces.find((ns) => ns.namespace === namespace)?.tags ?? []
}

function toggleKind(kind: Kind) {
  draftKind.value = draftKind.value.includes(kind)
    ? draftKind.value.filter((k) => k !== kind)
    : [...draftKind.value, kind]
}

const draftSortDir = ref<'asc' | 'desc'>(props.sortDir)
const draftKind = ref<Kind[]>(props.kind)
// Date "AAAA-MM-GG" del campo nativo; stringa vuota = nessun limite
const draftTakenFrom = ref(props.takenFrom ?? '')
const draftTakenTo = ref(props.takenTo ?? '')
const draftInteresting = ref(props.interesting ?? false)
const draftPost = ref<PostFilter | null>(props.post ?? null)
const draftArea = ref<GeoArea | null>(props.area ?? null)
const postOptions: { label: string; value: PostFilter | null }[] = [
  { label: 'Tutti', value: null },
  { label: 'In un post', value: 'IN_POST' },
  { label: 'Pubblicati', value: 'PUBLISHED' },
  { label: 'Mai pubblicati', value: 'NEVER_PUBLISHED' },
]
const invalidRange = computed(
  () => !!draftTakenFrom.value && !!draftTakenTo.value && draftTakenTo.value < draftTakenFrom.value,
)
// draft dei filtri tag come Map<tagId, Set<value>> per lookup rapido nei checkbox
const draftSelection = ref<Map<string, Set<string>>>(new Map())
// Pannelli aperti dell'accordion: ref stabile, popolato una volta al caricamento
// dei tag. Non va ricalcolato ad ogni render (es. su ogni click sui checkbox),
// altrimenti l'accordion riceverebbe un nuovo valore e richiuderebbe i
// pannelli che l'utente ha aperto/chiuso manualmente.
const activePanels = ref<string[]>([])

function cloneFromProps() {
  draftSortDir.value = props.sortDir
  draftKind.value = props.kind
  draftTakenFrom.value = props.takenFrom ?? ''
  draftTakenTo.value = props.takenTo ?? ''
  draftInteresting.value = props.interesting ?? false
  draftPost.value = props.post ?? null
  draftArea.value = props.area ?? null
  const map = new Map<string, Set<string>>()
  for (const filter of props.tagFilters) map.set(filter.tagId, new Set(filter.values))
  draftSelection.value = map
}

// Ogni apertura riparte dai filtri correnti dello store, non da quelli
// dell'apertura precedente (che potrebbero essere stati annullati).
watch(
  () => props.visible,
  (visible) => {
    if (visible) {
      cloneFromProps()
      void tagsStore.fetchTags()
    }
  },
)

// Appena i tag sono disponibili, apre tutti i namespace di default. Non si riesegue sui click successivi perché
// namespaces cambia solo quando arrivano nuovi dati dal backend. immediate: i tag possono essere già nello store,
// caricati dal pannello di un'altra sezione (es. la mappa); senza, i namespace resterebbero tutti chiusi.
watch(
  () => tagsStore.namespaces,
  (namespaces) => {
    if (activePanels.value.length === 0) {
      activePanels.value = namespaces.map((ns) => ns.namespace)
    }
  },
  { immediate: true },
)

function isChecked(tagId: string, value: string): boolean {
  return draftSelection.value.get(tagId)?.has(value) ?? false
}

function toggleValue(tagId: string, value: string) {
  const map = new Map(draftSelection.value)
  const set = new Set(map.get(tagId) ?? [])
  if (set.has(value)) set.delete(value)
  else set.add(value)
  if (set.size > 0) map.set(tagId, set)
  else map.delete(tagId)
  draftSelection.value = map
}

function resetDraft() {
  draftSelection.value = new Map()
  draftSortDir.value = 'desc'
  draftKind.value = []
  draftTakenFrom.value = ''
  draftTakenTo.value = ''
  draftInteresting.value = false
  draftPost.value = null
  draftArea.value = null
}

function applyFilters() {
  const tagFilters: TagFilterDto[] = []
  for (const [tagId, values] of draftSelection.value) {
    if (values.size > 0) tagFilters.push({ tagId, values: [...values] })
  }
  if (invalidRange.value) return
  emit('apply', {
    tagFilters,
    sortDir: draftSortDir.value,
    kind: draftKind.value,
    takenFrom: draftTakenFrom.value || null,
    takenTo: draftTakenTo.value || null,
    interesting: draftInteresting.value,
    post: draftPost.value,
    area: draftArea.value,
  })
  emit('update:visible', false)
}
</script>

<style scoped>
.area-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.5rem;
}

.post-filter {
  display: flex;
  flex-wrap: wrap;
  gap: 0.375rem;
  margin-top: 0.5rem;
}

.filter-header {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.filter-heading {
  margin: 0;
  font-size: 1.25rem;
  font-weight: 600;
}

.filter-section {
  padding: 0 0 1rem;
}

.filter-title {
  margin: 0.5rem 0;
}

.filter-hint {
  color: var(--ui-text-muted);
  margin: 0;
}

.date-range {
  display: flex;
  gap: 0.75rem;
}

.date-field {
  flex: 1;
  min-width: 0;
}

.filter-error {
  color: var(--ui-error);
  margin: 0.5rem 0 0;
}

.tag-group {
  margin-bottom: 0.75rem;
}

.tag-name {
  font-weight: 600;
  margin-bottom: 0.25rem;
}

.tag-values {
  display: flex;
  flex-wrap: wrap;
  gap: 0.75rem;
}

.tag-value {
  display: flex;
  align-items: center;
  gap: 0.35rem;
  cursor: pointer;
}

.filter-actions {
  display: flex;
  justify-content: flex-end;
  gap: 0.5rem;
  width: 100%;
}
</style>
