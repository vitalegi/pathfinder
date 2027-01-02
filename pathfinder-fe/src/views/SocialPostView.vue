<template>
  <div :inert="!!viewerMedia" class="post-page">
    <GalleryToolbar
      :selection-mode="false"
      :show-filters="false"
      :selectable="false"
      :title="post?.title ?? 'Post'"
    />
    <SocialTabs />

    <p v-if="error" class="empty">{{ error }}</p>
    <div v-else-if="post" class="post-body">
      <div class="post-head">
        <UButton
          icon="i-lucide-arrow-left"
          label="Post"
          color="neutral"
          variant="ghost"
          size="sm"
          :to="{ name: 'social-posts' }"
        />
        <UBadge :label="POST_STATUS_LABEL[draft.status]" :color="statusColor" variant="subtle" />
        <UTabs v-model="ratio" :items="ratioItems" :content="false" size="xs" class="ratio" />
      </div>

      <!-- Striscia ordinata dei media nel ritaglio del social; tap = viewer, frecce o trascinamento = ordine -->
      <ol class="strip" :style="{ '--ratio': ratio === '1:1' ? '1 / 1' : '4 / 5' }">
        <li
          v-for="(item, index) in items"
          :key="item.mediaId"
          class="strip-item"
          data-test="post-media"
          :data-id="item.mediaId"
          draggable="true"
          :class="{ 'drop-target': dropIndex === index }"
          @dragstart="dragIndex = index"
          @dragover.prevent="dropIndex = index"
          @dragleave="dropIndex = null"
          @drop.prevent="drop(index)"
          @dragend="dragIndex = dropIndex = null"
        >
          <button
            class="crop"
            type="button"
            :aria-label="`Apri ${item.filename}`"
            @click="openMedia(item.mediaId)"
          >
            <img :src="thumb(item)" :alt="item.filename" draggable="false" />
            <span class="position">{{ index + 1 }}</span>
          </button>
          <div class="strip-actions">
            <UButton
              :data-test="`move-prev-${item.mediaId}`"
              icon="i-lucide-chevron-left"
              size="xs"
              color="neutral"
              variant="ghost"
              aria-label="Sposta prima"
              :disabled="index === 0"
              @click="move(index, -1)"
            />
            <UButton
              :data-test="`remove-${item.mediaId}`"
              icon="i-lucide-x"
              size="xs"
              color="neutral"
              variant="ghost"
              aria-label="Togli dal post"
              @click="remove(index)"
            />
            <UButton
              :data-test="`move-next-${item.mediaId}`"
              icon="i-lucide-chevron-right"
              size="xs"
              color="neutral"
              variant="ghost"
              aria-label="Sposta dopo"
              :disabled="index === items.length - 1"
              @click="move(index, 1)"
            />
          </div>
        </li>
        <li class="strip-item">
          <button
            class="crop add"
            type="button"
            data-test="add-media"
            aria-label="Aggiungi media dalla galleria"
            @click="addMedia"
          >
            <UIcon name="i-lucide-plus" class="add-icon" />
          </button>
        </li>
      </ol>

      <div class="fields">
        <UFormField label="Titolo">
          <UInput v-model="draft.title" data-test="title" class="w-full" />
        </UFormField>
        <UFormField label="Didascalia">
          <UTextarea
            v-model="draft.caption"
            data-test="caption"
            :rows="4"
            autoresize
            class="w-full"
          />
        </UFormField>
        <UFormField label="Data di pubblicazione">
          <UInput v-model="publishDate" data-test="publish-date" type="date" class="w-full" />
        </UFormField>
        <UFormField
          label="Tag del post"
          help="Il pulsante + apre la galleria filtrata con questi tag"
        >
          <ul class="chips">
            <li v-for="(tag, index) in draft.tags" :key="`${tag.tagId}-${tag.value}`" class="chip">
              <span>{{ tagLabel(tag) }}</span>
              <button
                type="button"
                class="chip-remove"
                :aria-label="`Togli ${tag.value}`"
                @click="removeTag(index)"
              >
                <UIcon name="i-lucide-x" />
              </button>
            </li>
            <li v-if="draft.tags.length === 0" class="hint">Nessun tag</li>
          </ul>
          <USelect
            v-if="tagSuggestions.length > 0"
            :model-value="undefined"
            :items="tagSuggestions"
            placeholder="Aggiungi un tag dei media"
            class="w-full mt-2"
            @update:model-value="addTag"
          />
        </UFormField>
      </div>

      <div class="actions">
        <UButton
          data-test="share-post"
          label="Condividi"
          icon="i-lucide-share"
          color="neutral"
          variant="outline"
          :disabled="items.length === 0"
          @click="shareOpen = true"
        />
        <UButton
          v-for="action in statusActions"
          :key="action.status"
          :data-test="`status-${action.status}`"
          :label="action.label"
          :color="action.primary ? 'primary' : 'neutral'"
          :variant="action.primary ? 'solid' : 'outline'"
          :loading="saving"
          @click="save(action.status)"
        />
        <UButton
          data-test="save"
          label="Salva"
          :disabled="!dirty"
          :loading="saving"
          @click="save()"
        />
        <UButton
          data-test="delete"
          label="Elimina post"
          color="error"
          variant="ghost"
          icon="i-lucide-trash-2"
          @click="confirmDelete = true"
        />
      </div>
    </div>
    <p v-else class="empty">Caricamento…</p>
  </div>

  <PhotoViewer
    v-if="viewerMedia"
    :media="viewerMedia"
    :selected="[]"
    :selection-mode="false"
    :prev-media="viewerNeighbour(-1)"
    :next-media="viewerNeighbour(1)"
    :can-download="session.can('DOWNLOAD_MEDIA')"
    :can-delete="false"
    @close="closeMedia"
    @prev="goToOffset(-1)"
    @next="goToOffset(1)"
    @download="void downloadMedia([viewerMedia.mediaId])"
  />

  <!-- File a piena qualità nell'ordine della striscia, per pubblicarli dal telefono -->
  <ShareDialog
    :open="shareOpen"
    :media="items"
    :caption="draft.caption.trim() || undefined"
    @update:open="(open: boolean) => (shareOpen = open)"
  />

  <ConfirmDialog
    :open="confirmDelete"
    title="Eliminare il post?"
    description="I media restano in galleria: si elimina solo il post."
    confirm-label="Elimina post"
    :loading="saving"
    @update:open="(open: boolean) => !saving && (confirmDelete = open)"
    @confirm="removePost"
  />
</template>

<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { useToast } from '@nuxt/ui/composables'
import GalleryToolbar from '@/components/GalleryToolbar.vue'
import SocialTabs from '@/components/SocialTabs.vue'
import PhotoViewer from '@/components/PhotoViewer.vue'
import ConfirmDialog from '@/components/ConfirmDialog.vue'
import ShareDialog from '@/components/ShareDialog.vue'
import { useSessionStore } from '@/stores/session'
import { useTagsStore } from '@/stores/tags'
import { useMediaStore } from '@/stores/media'
import { deletePost, getPost, updatePost } from '@/services/socialPosts'
import { downloadMedia } from '@/services/mediaDownload'
import { pickAsset } from '@/types/media'
import type { MediaSummaryDto, MediaTagValueDto, PostStatus, SocialPostDto } from '@/types/media'
import { POST_STATUS_LABEL, moveItem, tagFiltersOf } from '@/utils/socialPosts'
import { dateKeyInRome } from '@/utils/onThisDay'

/**
 * Dettaglio di un post per i social (issue #76): media in ordine nel ritaglio scelto (1:1 o 4:5, solo vista),
 * titolo, didascalia, data, tag e stato. Le modifiche si salvano con "Salva" o con i pulsanti di stato.
 */
const props = defineProps<{ postId: string; mediaId?: string }>()

const router = useRouter()
const toast = useToast()
const session = useSessionStore()
const tagsStore = useTagsStore()

interface Draft {
  title: string
  caption: string
  publishDate: string | null
  status: PostStatus
  tags: MediaTagValueDto[]
}

const post = ref<SocialPostDto | null>(null)
const error = ref<string | null>(null)
const items = ref<MediaSummaryDto[]>([])
const draft = ref<Draft>({ title: '', caption: '', publishDate: null, status: 'DRAFT', tags: [] })
const saving = ref(false)
const confirmDelete = ref(false)
const shareOpen = ref(false)
const ratio = ref<'1:1' | '4:5'>('4:5')
const ratioItems = [
  { label: '4:5', value: '4:5' },
  { label: '1:1', value: '1:1' },
]
const dragIndex = ref<number | null>(null)
const dropIndex = ref<number | null>(null)

function reset(value: SocialPostDto) {
  post.value = value
  items.value = [...value.media]
  draft.value = {
    title: value.title,
    caption: value.caption,
    publishDate: value.publishDate,
    status: value.status,
    tags: [...value.tags],
  }
}

onMounted(async () => {
  void tagsStore.fetchTags()
  try {
    reset(await getPost(props.postId))
  } catch {
    error.value = 'Post non trovato'
  }
})

// Il campo data nativo usa "" per "nessuna data"
const publishDate = computed({
  get: () => draft.value.publishDate ?? '',
  set: (value: string) => (draft.value.publishDate = value || null),
})

const statusColor = computed(() =>
  draft.value.status === 'PUBLISHED'
    ? 'success'
    : draft.value.status === 'READY'
      ? 'warning'
      : 'neutral',
)

const statusActions = computed<{ status: PostStatus; label: string; primary: boolean }[]>(() => {
  if (draft.value.status === 'DRAFT')
    return [{ status: 'READY', label: 'Segna come da pubblicare', primary: true }]
  if (draft.value.status === 'READY')
    return [
      { status: 'PUBLISHED', label: 'Segna come pubblicato', primary: true },
      { status: 'DRAFT', label: 'Torna in bozza', primary: false },
    ]
  return [{ status: 'READY', label: 'Riporta da pubblicare', primary: false }]
})

const request = computed(() => ({
  ...draft.value,
  title: draft.value.title.trim(),
  mediaIds: items.value.map((m) => m.mediaId),
}))

const dirty = computed(() => {
  if (!post.value) return false
  const saved = {
    title: post.value.title,
    caption: post.value.caption,
    publishDate: post.value.publishDate,
    status: post.value.status,
    tags: post.value.tags,
    mediaIds: post.value.media.map((m) => m.mediaId),
  }
  return JSON.stringify(saved) !== JSON.stringify(request.value)
})

async function save(status?: PostStatus) {
  if (!post.value || saving.value) return
  if (!request.value.title) {
    toast.add({ title: 'Il titolo è obbligatorio', color: 'error' })
    return
  }
  const body = { ...request.value }
  if (status) {
    body.status = status
    // Pubblicato senza data: oggi
    if (status === 'PUBLISHED' && !body.publishDate) body.publishDate = dateKeyInRome(new Date())
  }
  saving.value = true
  try {
    reset(await updatePost(props.postId, body))
    toast.add({ title: 'Post salvato', color: 'success' })
  } catch {
    toast.add({ title: 'Salvataggio non riuscito, riprova', color: 'error' })
  } finally {
    saving.value = false
  }
}

function move(index: number, offset: number) {
  items.value = moveItem(items.value, index, offset)
}

function drop(index: number) {
  if (dragIndex.value !== null)
    items.value = moveItem(items.value, dragIndex.value, index - dragIndex.value)
  dragIndex.value = dropIndex.value = null
}

function remove(index: number) {
  items.value = items.value.filter((_, i) => i !== index)
}

function thumb(item: MediaSummaryDto): string {
  return pickAsset(item, ['THUMB_LARGE', 'PREVIEW'])?.url ?? ''
}

// Tag: etichetta "Album: Valmalenco"; suggerimenti dai tag dei media del post, esclusi gli EXIF e quelli già scelti
function tagLabel(tag: MediaTagValueDto): string {
  const info = tagsStore.tagIndex.get(tag.tagId)
  return info ? `${info.name}: ${tag.value}` : tag.value
}

const tagSuggestions = computed(() => {
  const chosen = new Set(draft.value.tags.map((t) => `${t.tagId}|${t.value}`))
  const seen = new Set<string>()
  const result: { label: string; value: string }[] = []
  for (const item of items.value) {
    for (const tag of item.tags) {
      const key = `${tag.tagId}|${tag.value}`
      const info = tagsStore.tagIndex.get(tag.tagId)
      if (!info || info.namespace === 'EXIF' || chosen.has(key) || seen.has(key)) continue
      seen.add(key)
      result.push({ label: tagLabel(tag), value: key })
    }
  }
  return result.sort((a, b) => a.label.localeCompare(b.label))
})

function addTag(key: string | undefined) {
  if (!key) return
  const [tagId, ...rest] = key.split('|')
  draft.value.tags = [...draft.value.tags, { tagId: tagId!, value: rest.join('|') }]
}

function removeTag(index: number) {
  draft.value.tags = draft.value.tags.filter((_, i) => i !== index)
}

// "+": la galleria riparte da zero, filtrata con i tag del post; la selezione potrà aggiungere i media a questo post
async function addMedia() {
  if (dirty.value) await save()
  const mediaStore = useMediaStore()
  mediaStore.reset()
  const query: Record<string, string> = { sort: 'desc' }
  if (draft.value.tags.length > 0) query.tags = JSON.stringify(tagFiltersOf(draft.value.tags))
  query.addTo = props.postId
  await router.push({ name: 'home', query })
}

async function removePost() {
  saving.value = true
  try {
    await deletePost(props.postId)
    confirmDelete.value = false
    await router.replace({ name: 'social-posts' })
  } catch {
    toast.add({ title: 'Eliminazione non riuscita, riprova', color: 'error' })
  } finally {
    saving.value = false
  }
}

// Viewer sui media del post, sulla rotta /social/posts/:postId/:mediaId
const viewerMedia = computed(() =>
  props.mediaId ? items.value.find((m) => m.mediaId === props.mediaId) : undefined,
)
const viewerIndex = computed(() => items.value.findIndex((m) => m.mediaId === props.mediaId))

function viewerNeighbour(offset: number): MediaSummaryDto | null {
  if (viewerIndex.value < 0) return null
  return items.value[viewerIndex.value + offset] ?? null
}

function openMedia(mediaId: string) {
  router.push({ name: 'social-post', params: { postId: props.postId, mediaId } })
}

function goToOffset(offset: number) {
  const target = viewerNeighbour(offset)
  if (target)
    router.replace({
      name: 'social-post',
      params: { postId: props.postId, mediaId: target.mediaId },
    })
}

function closeMedia() {
  router.replace({ name: 'social-post', params: { postId: props.postId } })
}

watch(
  () => props.postId,
  async (postId, old) => {
    if (postId === old) return
    try {
      reset(await getPost(postId))
    } catch {
      error.value = 'Post non trovato'
    }
  },
)
</script>

<style scoped>
.post-page {
  min-height: 100dvh;
  background: var(--ui-bg);
}

.post-body {
  text-align: left;
  max-width: 900px;
  margin: 0 auto;
  padding: 0.75rem 0.75rem 2rem;
}

.post-head {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  margin-bottom: 0.75rem;
}

.ratio {
  margin-left: auto;
  width: 7rem;
}

.strip {
  display: flex;
  gap: 0.75rem;
  overflow-x: auto;
  padding-bottom: 0.5rem;
  scroll-snap-type: x proximity;
}

.strip-item {
  flex: 0 0 auto;
  width: 9.5rem;
  scroll-snap-align: start;
  border-radius: 0.5rem;
}

.strip-item.drop-target {
  outline: 2px dashed var(--ui-primary);
  outline-offset: 2px;
}

.crop {
  position: relative;
  display: block;
  width: 100%;
  aspect-ratio: var(--ratio);
  overflow: hidden;
  border-radius: 0.5rem;
  background: var(--ui-bg-muted);
  cursor: pointer;
}

.crop img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

/* Numero d'ordine sopra la foto: bianco con ombra in entrambi i temi */
.position {
  position: absolute;
  top: 0.375rem;
  left: 0.375rem;
  color: white;
  font-weight: 600;
  font-size: 0.875rem;
  text-shadow: 0 0 4px rgba(0, 0, 0, 0.7);
}

.add {
  display: flex;
  align-items: center;
  justify-content: center;
  border: 2px dashed var(--ui-border);
  background: transparent;
  color: var(--ui-text-muted);
}

.add-icon {
  width: 2rem;
  height: 2rem;
}

.strip-actions {
  display: flex;
  justify-content: space-between;
  margin-top: 0.25rem;
}

.fields {
  display: flex;
  flex-direction: column;
  gap: 1rem;
  margin-top: 1rem;
}

.chips {
  display: flex;
  flex-wrap: wrap;
  gap: 0.375rem;
}

.chip {
  display: inline-flex;
  align-items: center;
  gap: 0.25rem;
  padding: 0.125rem 0.25rem 0.125rem 0.625rem;
  border-radius: 999px;
  background: var(--ui-bg-elevated);
  color: var(--ui-text);
  font-size: 0.8125rem;
}

.chip-remove {
  display: inline-flex;
  padding: 0.125rem;
  border-radius: 999px;
  color: var(--ui-text-muted);
}

.hint {
  font-size: 0.8125rem;
  color: var(--ui-text-muted);
}

.actions {
  display: flex;
  flex-wrap: wrap;
  gap: 0.5rem;
  margin-top: 1.5rem;
}

.empty {
  padding: 2rem 1rem;
  text-align: center;
  color: var(--ui-text-muted);
}
</style>
