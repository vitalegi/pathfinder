<template>
  <div :inert="!!currentMedia" class="gallery-page">
    <GalleryToolbar
      :selection-mode="selectionMode"
      :show-filters="isGallery || isSocial"
      :title="toolbarTitle"
      @open-filters="filtersOpen = true"
      @toggle-selection-mode="toggleSelectionMode"
    />
    <SocialTabs v-if="isSocial" />

    <PhotoGrid
      class="gallery-page__grid"
      :items="list.items"
      :selected="selectedIds"
      :selection-mode="selectionMode"
      :loading="list.loading"
      :has-more="list.hasMore"
      :sections-by-year="isOnThisDay"
      :dim-used="isSocial"
      :captions="picCaptions"
      :empty-text="emptyText"
      @open="openPhoto"
      @toggle-selection="toggleSelection"
      @load-more="loadMore"
    />
  </div>

  <PhotoViewer
    v-if="currentMedia"
    :media="currentMedia"
    :selected="selectedIds"
    :selection-mode="selectionMode"
    :prev-media="neighbour(-1)"
    :next-media="neighbour(1)"
    :can-download="session.can('DOWNLOAD_MEDIA')"
    :can-delete="session.can('DELETE_MEDIA')"
    :can-edit="session.can('EDIT_MEDIA')"
    :can-social="session.can('MANAGE_SOCIAL')"
    :trash="isTrash"
    :lucky="isLucky"
    @close="closePhoto"
    @edit="editOpen = true"
    @interesting="(value: boolean) => void markInteresting([currentMedia!.mediaId], value, true)"
    @prev="goToOffset(-1)"
    @next="goToOffset(1)"
    @toggle-selection="toggleSelection(currentMedia.mediaId)"
    @download="void downloadMedia([currentMedia.mediaId])"
    @delete="askConfirmation('delete', [currentMedia.mediaId], true)"
    @restore="void restore([currentMedia.mediaId], true)"
    @purge="askConfirmation('purge', [currentMedia.mediaId], true)"
  />

  <FilterSheet
    v-if="isGallery || isSocial"
    v-model:visible="filtersOpen"
    :tag-filters="activeFilters.tagFilters"
    :sort-dir="activeFilters.sortDir"
    :kind="activeFilters.kind"
    :taken-from="activeFilters.takenFrom"
    :taken-to="activeFilters.takenTo"
    :interesting="activeFilters.interesting"
    :post="activeFilters.post"
    :can-social="session.can('MANAGE_SOCIAL')"
    :hide-interesting="isSocial"
    @apply="applyFilters"
  />

  <SelectionBar
    v-if="selectionMode"
    :count="selectedIds.length"
    :can-download="session.can('DOWNLOAD_MEDIA')"
    :can-delete="session.can('DELETE_MEDIA')"
    :can-social="session.can('MANAGE_SOCIAL')"
    :all-interesting="allSelectedInteresting"
    :trash="isTrash"
    @interesting="(value: boolean) => void markInteresting(selectedIds, value, false)"
    @post="openPostPicker"
    @share="shareSelected"
    @download="downloadSelected"
    @delete="askConfirmation('delete', selectedIds, false)"
    @restore="void restore(selectedIds, false)"
    @purge="askConfirmation('purge', selectedIds, false)"
  />

  <MediaEditForm
    v-if="currentMedia && editOpen"
    :open="editOpen"
    :media="currentMedia"
    :tags="currentTags"
    :saving="saving"
    @update:open="(open: boolean) => !saving && (editOpen = open)"
    @save="saveMetadata"
  />

  <PostPicker
    :open="postPickerOpen"
    :count="selectedIds.length"
    :posts="socialPostsStore.posts"
    :published-count="selectedPublishedCount"
    :preferred-post-id="addToPostId"
    :loading="busy"
    @update:open="(open: boolean) => !busy && (postPickerOpen = open)"
    @create="void createPostFromSelection()"
    @add="(postId: string) => void addSelectionToPost(postId)"
  />

  <ConfirmDialog
    :open="pending !== null"
    :title="confirmation.title"
    :description="confirmation.description"
    :confirm-label="confirmation.confirmLabel"
    :loading="busy"
    @update:open="(open: boolean) => !open && !busy && (pending = null)"
    @confirm="confirmPending"
  />
</template>

<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useToast } from '@nuxt/ui/composables'
import PhotoGrid from '@/components/PhotoGrid.vue'
import PhotoViewer from '@/components/PhotoViewer.vue'
import GalleryToolbar from '@/components/GalleryToolbar.vue'
import FilterSheet from '@/components/FilterSheet.vue'
import SelectionBar from '@/components/SelectionBar.vue'
import ConfirmDialog from '@/components/ConfirmDialog.vue'
import MediaEditForm from '@/components/MediaEditForm.vue'
import PostPicker from '@/components/PostPicker.vue'
import SocialTabs from '@/components/SocialTabs.vue'
import { useSocialPostsStore } from '@/stores/socialPosts'
import { addToPost, createPost } from '@/services/socialPosts'
import { publishedCount } from '@/utils/socialPosts'
import { useMediaStore, type GalleryFilters } from '@/stores/media'
import { useOnThisDayStore } from '@/stores/onThisDay'
import { usePicOfTheDayStore } from '@/stores/picOfTheDay'
import { useLuckyStore } from '@/stores/lucky'
import { formatPicDay } from '@/utils/picOfTheDay'
import { useSessionStore } from '@/stores/session'
import { useTrashStore } from '@/stores/trash'
import { useSocialStore } from '@/stores/social'
import { setInteresting } from '@/services/mediaInteresting'
import { useTagsStore } from '@/stores/tags'
import { updateMediaMetadata } from '@/services/mediaMetadata'
import { resolveTags } from '@/utils/mediaInfo'
import type { UpdateMediaMetadataRequest } from '@/utils/metadataEdit'
import { deleteMedia, purgeMedia, restoreMedia } from '@/services/mediaTrash'
import { dateKeyInRome, dayInRome, formatDayLabel } from '@/utils/onThisDay'
import type { FilterPayload, Kind, MediaSummaryDto, PostFilter, TagFilterDto } from '@/types/media'
import { downloadMedia } from '@/services/mediaDownload'
import { isIsoDate } from '@/utils/dateFilter'
import { gridRoute, viewerRoute, type GalleryMode } from '@/utils/galleryRoutes'

/**
 * gallery:   tutti i media, con filtri riflessi nella query string
 * onThisDay: "Accadde oggi", i media scattati nel giorno e mese di oggi, divisi per anno e senza filtri
 * picOfTheDay: "Pic of the day", un media al giorno scelto dal backend (storico di un anno), uno per riga
 *   sotto la data, senza filtri
 * trash:     Cestino, i media eliminati (si ripristinano o si eliminano definitivamente), senza filtri
 * lucky:     "Mi sento fortunato", media a caso direttamente nel viewer; avanti = un altro a caso, indietro = quelli già usciti
 * social:    "Social", i media segnati come "interessanti" per i post, dal più recente, senza filtri
 */
type Mode = GalleryMode
const props = withDefaults(defineProps<{ mediaId?: string; mode?: Mode }>(), {
  mediaId: undefined,
  mode: 'gallery',
})

const route = useRoute()
const router = useRouter()
const mediaStore = useMediaStore()
const session = useSessionStore()
const onThisDayStore = useOnThisDayStore()
const picOfTheDayStore = usePicOfTheDayStore()
const luckyStore = useLuckyStore()
const trashStore = useTrashStore()
const socialStore = useSocialStore()
const toast = useToast()

const isGallery = computed(() => props.mode === 'gallery')
const isOnThisDay = computed(() => props.mode === 'onThisDay')
const isTrash = computed(() => props.mode === 'trash')
const isLucky = computed(() => props.mode === 'lucky')
const isSocial = computed(() => props.mode === 'social')
/** Filtri del pannello della sezione: la galleria e la scheda "Interessanti" hanno i loro */
const activeFilters = computed(() => (isSocial.value ? socialStore.filters : mediaStore.filters))
// Lista mostrata: gli store espongono gli stessi campi per griglia e viewer
const list = computed(() => {
  if (props.mode === 'onThisDay') return onThisDayStore
  if (props.mode === 'picOfTheDay') return picOfTheDayStore
  if (props.mode === 'trash') return trashStore
  if (props.mode === 'lucky') return luckyStore
  if (props.mode === 'social') return socialStore
  return mediaStore
})
// "Pic of the day": la data sopra ogni foto
const picCaptions = computed(() => {
  if (props.mode !== 'picOfTheDay' || !picOfTheDayStore.day) return undefined
  const today = picOfTheDayStore.day
  return Object.fromEntries(
    Object.entries(picOfTheDayStore.dayByMediaId).map(([mediaId, day]) => [
      mediaId,
      formatPicDay(day, today),
    ]),
  )
})
const toolbarTitle = computed(() => {
  if (props.mode === 'picOfTheDay') return 'Pic of the day'
  if (props.mode === 'trash') return 'Cestino'
  if (props.mode === 'lucky') return 'Mi sento fortunato'
  if (props.mode === 'social') return 'Social'
  if (props.mode === 'onThisDay' && onThisDayStore.day)
    return `Accadde oggi · ${formatDayLabel(onThisDayStore.day)}`
  return undefined
})
const emptyText = computed(() => {
  if (props.mode === 'onThisDay') return 'Nessuna foto o video scattati in questo giorno'
  if (props.mode === 'picOfTheDay')
    return picOfTheDayStore.error ?? 'Non ci sono ancora foto o video'
  if (props.mode === 'trash') return trashStore.error ?? 'Il Cestino è vuoto'
  if (props.mode === 'lucky') return luckyStore.error ?? 'Non ci sono ancora foto o video'
  if (props.mode === 'social')
    return socialStore.error ?? 'Nessun media interessante: segnali con la stella'
  return undefined
})

// Se l'app resta aperta oltre la mezzanotte, tornando in primo piano si passa al nuovo giorno
function loadToday() {
  const now = new Date()
  if (props.mode === 'onThisDay') void onThisDayStore.loadDay(dayInRome(now))
  else if (props.mode === 'picOfTheDay') void picOfTheDayStore.loadDay(dateKeyInRome(now))
}

function onVisibilityChange() {
  if (document.visibilityState === 'visible') loadToday()
}

const selectedIds = ref<string[]>([])
const selectionMode = ref(false)
const filtersOpen = ref(false)

function parseTagFiltersFromQuery(raw: unknown): TagFilterDto[] {
  if (typeof raw !== 'string' || !raw) return []
  try {
    const parsed = JSON.parse(raw)
    if (Array.isArray(parsed)) return parsed as TagFilterDto[]
  } catch {
    // query string malformata (es. modificata a mano): la ignoriamo
  }
  return []
}

function parsePostFilter(raw: unknown): PostFilter | null {
  return raw === 'IN_POST' || raw === 'PUBLISHED' || raw === 'NEVER_PUBLISHED' ? raw : null
}

function parseKindFiltersFromQuery(raw: unknown): Kind[] {
  if (typeof raw !== 'string' || !raw) return []
  try {
    const parsed = JSON.parse(raw)
    if (Array.isArray(parsed)) return parsed as Kind[]
  } catch {
    // query string malformata (es. modificata a mano): la ignoriamo
  }
  return []
}

// Bootstrap: se è la prima volta in questa sessione (store vuoto), legge i
// filtri (incluso tagFilters) dalla query string e carica la prima pagina.
// Se lo store ha già dati (si torna da un overlay o da un'altra route), non
// tocca nulla: scroll e dati restano quelli di prima, nessun refetch.
onMounted(async () => {
  // Il Cestino si rilegge sempre: il backend elimina definitivamente i media scaduti
  if (isTrash.value) {
    await trashStore.load()
    return
  }
  if (isLucky.value) {
    await startLucky()
    return
  }
  // "Social" si rilegge quando un media è stato segnato altrove (store.loaded torna false).
  // Alla prima apertura i filtri arrivano dalla query string, poi restano quelli dello store
  // (anche tornando dalla scheda "Post", che non ha la query string).
  if (isSocial.value) {
    if (!socialStore.started) socialStore.filters = { ...filtersFromQuery(), interesting: false }
    else syncFiltersToQuery(socialStore.filters)
    if (!socialStore.loaded) await socialStore.load()
    return
  }
  if (!isGallery.value) {
    loadToday()
    document.addEventListener('visibilitychange', onVisibilityChange)
    return
  }
  if (mediaStore.items.length === 0) {
    mediaStore.filters = filtersFromQuery()
    await mediaStore.fetchNextPage()
  }
})

function filtersFromQuery(): GalleryFilters {
  return {
    sortDir: route.query.sort === 'asc' ? 'asc' : 'desc',
    kind: parseKindFiltersFromQuery(route.query.kind),
    tagFilters: parseTagFiltersFromQuery(route.query.tags),
    takenFrom: isIsoDate(route.query.from) ? route.query.from : null,
    takenTo: isIsoDate(route.query.to) ? route.query.to : null,
    interesting: route.query.interesting === '1',
    post: parsePostFilter(route.query.post),
  }
}

onUnmounted(() => {
  document.removeEventListener('visibilitychange', onVisibilityChange)
})

const currentMedia = computed(() => (props.mediaId ? list.value.byId(props.mediaId) : undefined))

const currentIndex = computed(() =>
  props.mediaId ? list.value.items.findIndex((m) => m.mediaId === props.mediaId) : -1,
)
/** Media prima (-1) o dopo (+1) quello aperto nel viewer, null ai bordi di quanto caricato */
function neighbour(offset: number): MediaSummaryDto | null {
  if (currentIndex.value < 0) return null
  return list.value.items[currentIndex.value + offset] ?? null
}

function toggleSelection(mediaId: string) {
  const index = selectedIds.value.indexOf(mediaId)
  if (index >= 0) {
    selectedIds.value = [
      ...selectedIds.value.slice(0, index),
      ...selectedIds.value.slice(index + 1),
    ]
  } else {
    selectedIds.value = [...selectedIds.value, mediaId]
    // Selezionare un elemento (long-press, tasto destro, check nel viewer)
    // attiva la modalità selezione anche se non partita dal bottone "Seleziona".
    selectionMode.value = true
  }
}

function toggleSelectionMode() {
  if (selectionMode.value) {
    selectionMode.value = false
    selectedIds.value = []
  } else {
    selectionMode.value = true
  }
}

// Tiene traccia se il viewer è stato aperto da un click nella griglia (in
// questo caso "chiudi" può fare back() in sicurezza) oppure da un link
// diretto/deep-link (in questo caso back() potrebbe uscire dall'app, quindi
// navighiamo esplicitamente alla griglia).
let openedInternally = props.mediaId === undefined

function openPhoto(mediaId: string) {
  openedInternally = true
  router.push({ ...viewerRoute(props.mode, mediaId), query: route.query })
}

function closePhoto() {
  if (openedInternally) {
    router.back()
  } else {
    router.replace({ ...gridRoute(props.mode), query: route.query })
  }
}

async function goToOffset(offset: number) {
  const nextIndex = currentIndex.value + offset
  if (nextIndex < 0) return

  // "Mi sento fortunato" ha sempre il media successivo già pronto: ci si sposta subito e si prepara il prossimo
  if (isLucky.value) {
    const target = list.value.items[nextIndex]
    if (!target) return
    router.replace(viewerRoute('lucky', target.mediaId))
    if (nextIndex === list.value.items.length - 1) void list.value.fetchNextPage()
    return
  }

  // Se siamo vicini alla fine di quello che abbiamo caricato, carichiamo
  // subito la pagina successiva così "avanti" non resta mai bloccato.
  if (nextIndex >= list.value.items.length - 1 && list.value.hasMore) {
    await list.value.fetchNextPage()
  }

  const target = list.value.items[nextIndex]
  if (!target) return

  router.replace({ ...viewerRoute(props.mode, target.mediaId), query: route.query })
}

// "Mi sento fortunato": ogni visita riparte (dal media del link, se c'è) e apre subito il viewer
async function startLucky() {
  const first = await luckyStore.start(props.mediaId)
  if (first && first !== props.mediaId) router.replace(viewerRoute('lucky', first))
}

// Dal menu si può riaprire la sezione mentre il viewer è aperto: si riparte con un altro media
watch(
  () => props.mediaId,
  (mediaId) => {
    if (isLucky.value && mediaId === undefined && !luckyStore.loading) void startLucky()
  },
)

function loadMore() {
  void list.value.fetchNextPage()
}

async function applyFilters(payload: FilterPayload) {
  if (isSocial.value) await socialStore.setFilters(payload)
  else await mediaStore.setFilters(payload)
}

// Azioni sulla selezione multipla: endpoint backend non ancora esposti
// (definiti solo a livello di contratto: POST /media/share, /media/download,
// /media/delete). Wiring pronto, da completare quando saranno disponibili.
async function shareSelected() {
  // TODO: POST /media/share con selectedIds, poi apertura pannello share di sistema
}

async function downloadSelected() {
  void downloadMedia(selectedIds.value)
}

// Eliminazione, ripristino ed eliminazione definitiva (Cestino). Eliminare chiede conferma; ripristinare no.
type PendingAction = { kind: 'delete' | 'purge'; mediaIds: string[]; fromViewer: boolean }
const pending = ref<PendingAction | null>(null)
const busy = ref(false)

const confirmation = computed(() => {
  const count = pending.value?.mediaIds.length ?? 0
  const subject = count === 1 ? 'il media' : `${count} media`
  if (pending.value?.kind === 'purge') {
    return {
      title: `Eliminare definitivamente ${subject}?`,
      description:
        'Non sarà più possibile recuperarlo, nemmeno con una nuova ingestion dello stesso file.',
      confirmLabel: 'Elimina definitivamente',
    }
  }
  return {
    title: `Spostare ${subject} nel Cestino?`,
    description:
      'Dal Cestino si può ripristinare entro 30 giorni, poi viene eliminato definitivamente.',
    confirmLabel: 'Elimina',
  }
})

function askConfirmation(kind: PendingAction['kind'], mediaIds: string[], fromViewer: boolean) {
  if (mediaIds.length === 0) return
  pending.value = { kind, mediaIds: [...mediaIds], fromViewer }
}

/** Dopo che i media sono spariti dalla lista: il viewer passa al media accanto, la selezione si chiude. */
function afterRemoval(fromViewer: boolean, next: MediaSummaryDto | null) {
  if (fromViewer) {
    if (next) router.replace({ ...viewerRoute(props.mode, next.mediaId), query: route.query })
    else router.replace({ ...gridRoute(props.mode), query: route.query })
  } else {
    selectionMode.value = false
    selectedIds.value = []
  }
}

async function confirmPending() {
  const action = pending.value
  if (!action || busy.value) return
  const next = action.fromViewer ? (neighbour(1) ?? neighbour(-1)) : null
  busy.value = true
  try {
    if (action.kind === 'delete') await deleteMedia(action.mediaIds)
    else await purgeMedia(action.mediaIds)
    pending.value = null
    afterRemoval(action.fromViewer, next)
  } catch {
    toast.add({ title: 'Operazione non riuscita, riprova', color: 'error' })
  } finally {
    busy.value = false
  }
}

async function restore(mediaIds: string[], fromViewer: boolean) {
  if (mediaIds.length === 0 || busy.value) return
  const next = fromViewer ? (neighbour(1) ?? neighbour(-1)) : null
  busy.value = true
  try {
    await restoreMedia([...mediaIds])
    afterRemoval(fromViewer, next)
  } catch {
    toast.add({ title: 'Ripristino non riuscito, riprova', color: 'error' })
  } finally {
    busy.value = false
  }
}

// Media "interessanti" per i social (permesso MANAGE_SOCIAL). Nella sezione "Social" togliere il segno fa
// uscire il media dalla lista: il viewer passa al media accanto, come dopo un'eliminazione.
const allSelectedInteresting = computed(
  () =>
    selectedIds.value.length > 0 &&
    selectedIds.value.every((id) => list.value.byId(id)?.interesting === true),
)

async function markInteresting(mediaIds: string[], value: boolean, fromViewer: boolean) {
  if (mediaIds.length === 0 || busy.value) return
  const leavesTheList = isSocial.value && !value
  const next = leavesTheList && fromViewer ? (neighbour(1) ?? neighbour(-1)) : null
  busy.value = true
  try {
    await setInteresting([...mediaIds], value)
    if (leavesTheList) afterRemoval(fromViewer, next)
    else if (!fromViewer) toggleSelectionMode()
    if (fromViewer)
      toast.add({
        title: value ? 'Segnato come interessante' : 'Tolto da interessanti',
        color: 'success',
      })
  } catch {
    toast.add({ title: 'Operazione non riuscita, riprova', color: 'error' })
  } finally {
    busy.value = false
  }
}

// Post per i social dalla selezione: nuovo post o aggiunta a uno esistente. Con "+" dal dettaglio di un post la
// galleria si apre con `addTo=<postId>`: quel post è il primo della lista e dopo l'aggiunta si torna al post.
const socialPostsStore = useSocialPostsStore()
const postPickerOpen = ref(false)
const addToPostId = computed(() =>
  typeof route.query.addTo === 'string' ? route.query.addTo : undefined,
)
const selectedPublishedCount = computed(() =>
  publishedCount(
    selectedIds.value
      .map((id) => list.value.byId(id))
      .filter((m): m is MediaSummaryDto => m !== undefined),
  ),
)

function openPostPicker() {
  if (selectedIds.value.length === 0) return
  postPickerOpen.value = true
  if (!socialPostsStore.loaded) void socialPostsStore.load()
}

async function createPostFromSelection() {
  if (busy.value) return
  busy.value = true
  try {
    const post = await createPost([...selectedIds.value])
    postPickerOpen.value = false
    selectionMode.value = false
    selectedIds.value = []
    await router.push({ name: 'social-post', params: { postId: post.postId } })
  } catch {
    toast.add({ title: 'Creazione del post non riuscita, riprova', color: 'error' })
  } finally {
    busy.value = false
  }
}

async function addSelectionToPost(postId: string) {
  if (busy.value) return
  busy.value = true
  try {
    const post = await addToPost(postId, [...selectedIds.value])
    postPickerOpen.value = false
    selectionMode.value = false
    selectedIds.value = []
    if (postId === addToPostId.value) {
      await router.push({ name: 'social-post', params: { postId } })
    } else {
      toast.add({ title: `Aggiunti a «${post.title}»`, color: 'success' })
    }
  } catch {
    toast.add({ title: 'Aggiunta al post non riuscita, riprova', color: 'error' })
  } finally {
    busy.value = false
  }
}

// Modifica di data, posizione e tag dal viewer (permesso EDIT_MEDIA)
const tagsStore = useTagsStore()
const editOpen = ref(false)
const saving = ref(false)
const currentTags = computed(() =>
  currentMedia.value ? resolveTags(currentMedia.value, tagsStore.tagIndex) : [],
)

watch(
  () => props.mediaId,
  () => {
    if (!saving.value) editOpen.value = false
  },
)

async function saveMetadata(request: UpdateMediaMetadataRequest) {
  const media = currentMedia.value
  if (!media || saving.value) return
  saving.value = true
  try {
    await updateMediaMetadata(media.mediaId, request)
    editOpen.value = false
    toast.add({ title: 'Informazioni salvate', color: 'success' })
  } catch {
    toast.add({ title: 'Salvataggio non riuscito, riprova', color: 'error' })
  } finally {
    saving.value = false
  }
}

// Se i filtri cambiano (bottom sheet), sync automatico con la query string
// per far sopravvivere il F5.
watch(
  () => activeFilters.value,
  (filters) => {
    if (isGallery.value || isSocial.value) syncFiltersToQuery(filters)
  },
  { deep: true },
)

function syncFiltersToQuery(filters: GalleryFilters) {
  const query: Record<string, string> = { ...(route.query as Record<string, string>) }
  query.sort = filters.sortDir
  if (filters.tagFilters.length > 0) query.tags = JSON.stringify(filters.tagFilters)
  else delete query.tags
  if (filters.kind) query.kind = JSON.stringify(filters.kind)
  else delete query.kind
  if (filters.takenFrom) query.from = filters.takenFrom
  else delete query.from
  if (filters.takenTo) query.to = filters.takenTo
  else delete query.to
  if (filters.interesting) query.interesting = '1'
  else delete query.interesting
  if (filters.post) query.post = filters.post
  else delete query.post
  router.replace({ query })
}
</script>

<style scoped>
/* PhotoGrid ora scrolla al suo interno (necessario per la
   virtualizzazione), quindi gli serve un'altezza esplicita invece che
   crescere con il contenuto come faceva prima con lo scroll di pagina.
   `calc` sottrae il padding-top di 2rem impostato su .container in
   App.vue, unico offset esterno da tenere in conto qui. */
.gallery-page {
  display: flex;
  flex-direction: column;
  height: calc(100dvh - 2rem);
}

.gallery-page__grid {
  flex: 1;
  min-height: 0;
}
</style>
