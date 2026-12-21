<template>
  <div :inert="!!currentMedia" class="gallery-page">
    <GalleryToolbar
      :selection-mode="selectionMode"
      :show-filters="isGallery"
      :title="toolbarTitle"
      @open-filters="filtersOpen = true"
      @toggle-selection-mode="toggleSelectionMode"
    />

    <PhotoGrid
      class="gallery-page__grid"
      :items="list.items"
      :selected="selectedIds"
      :selection-mode="selectionMode"
      :loading="list.loading"
      :has-more="list.hasMore"
      :sections-by-year="isOnThisDay"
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
    @close="closePhoto"
    @prev="goToOffset(-1)"
    @next="goToOffset(1)"
    @toggle-selection="toggleSelection(currentMedia.mediaId)"
    @download="void downloadMedia([currentMedia.mediaId])"
  />

  <FilterSheet
    v-if="isGallery"
    v-model:visible="filtersOpen"
    :tag-filters="mediaStore.filters.tagFilters"
    :sort-dir="mediaStore.filters.sortDir"
    :kind="mediaStore.filters.kind"
    :taken-from="mediaStore.filters.takenFrom"
    :taken-to="mediaStore.filters.takenTo"
    @apply="applyFilters"
  />

  <SelectionBar
    v-if="selectionMode"
    :count="selectedIds.length"
    :can-download="session.can('DOWNLOAD_MEDIA')"
    @share="shareSelected"
    @download="downloadSelected"
    @delete="deleteSelected"
  />
</template>

<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import PhotoGrid from '@/components/PhotoGrid.vue'
import PhotoViewer from '@/components/PhotoViewer.vue'
import GalleryToolbar from '@/components/GalleryToolbar.vue'
import FilterSheet from '@/components/FilterSheet.vue'
import SelectionBar from '@/components/SelectionBar.vue'
import { useMediaStore } from '@/stores/media'
import { useOnThisDayStore } from '@/stores/onThisDay'
import { usePicsOfTheDayStore } from '@/stores/picsOfTheDay'
import { useSessionStore } from '@/stores/session'
import { dateKeyInRome, dayInRome, formatDayLabel } from '@/utils/onThisDay'
import type { FilterPayload, Kind, MediaSummaryDto, TagFilterDto } from '@/types/media'
import { downloadMedia } from '@/services/mediaDownload'
import { isIsoDate } from '@/utils/dateFilter'
import { gridRoute, viewerRoute, type GalleryMode } from '@/utils/galleryRoutes'

/**
 * gallery:   tutti i media, con filtri riflessi nella query string
 * onThisDay: "Accadde oggi", i media scattati nel giorno e mese di oggi, divisi per anno e senza filtri
 * picsOfTheDay: "Pics of the day", i media del giorno scelti dal backend, senza filtri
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
const picsOfTheDayStore = usePicsOfTheDayStore()

const isGallery = computed(() => props.mode === 'gallery')
const isOnThisDay = computed(() => props.mode === 'onThisDay')
// Lista mostrata: gli store espongono gli stessi campi per griglia e viewer
const list = computed(() => {
  if (props.mode === 'onThisDay') return onThisDayStore
  if (props.mode === 'picsOfTheDay') return picsOfTheDayStore
  return mediaStore
})
const toolbarTitle = computed(() => {
  if (props.mode === 'picsOfTheDay') return 'Pics of the day'
  if (props.mode === 'onThisDay' && onThisDayStore.day)
    return `Accadde oggi · ${formatDayLabel(onThisDayStore.day)}`
  return undefined
})
const emptyText = computed(() => {
  if (props.mode === 'onThisDay') return 'Nessuna foto o video scattati in questo giorno'
  if (props.mode === 'picsOfTheDay')
    return picsOfTheDayStore.error ?? 'Non ci sono ancora foto o video'
  return undefined
})

// Se l'app resta aperta oltre la mezzanotte, tornando in primo piano si passa al nuovo giorno
function loadToday() {
  const now = new Date()
  if (props.mode === 'onThisDay') void onThisDayStore.loadDay(dayInRome(now))
  else if (props.mode === 'picsOfTheDay') void picsOfTheDayStore.loadDay(dateKeyInRome(now))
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
  if (!isGallery.value) {
    loadToday()
    document.addEventListener('visibilitychange', onVisibilityChange)
    return
  }
  if (mediaStore.items.length === 0) {
    const sortDir = route.query.sort === 'asc' ? 'asc' : 'desc'
    const kind = parseKindFiltersFromQuery(route.query.kind)
    const tagFilters = parseTagFiltersFromQuery(route.query.tags)
    const takenFrom = isIsoDate(route.query.from) ? route.query.from : null
    const takenTo = isIsoDate(route.query.to) ? route.query.to : null
    mediaStore.filters = { tagFilters, kind, sortDir, takenFrom, takenTo }
    await mediaStore.fetchNextPage()
  }
})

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

  // Se siamo vicini alla fine di quello che abbiamo caricato, carichiamo
  // subito la pagina successiva così "avanti" non resta mai bloccato.
  if (nextIndex >= list.value.items.length - 1 && list.value.hasMore) {
    await list.value.fetchNextPage()
  }

  const target = list.value.items[nextIndex]
  if (!target) return

  router.replace({ ...viewerRoute(props.mode, target.mediaId), query: route.query })
}

function loadMore() {
  void list.value.fetchNextPage()
}

async function applyFilters(payload: FilterPayload) {
  await mediaStore.setFilters(payload)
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

async function deleteSelected() {
  // TODO: POST /media/delete con selectedIds (soft-delete)
}

// Se i filtri cambiano (bottom sheet), sync automatico con la query string
// per far sopravvivere il F5.
watch(
  () => mediaStore.filters,
  (filters) => {
    if (!isGallery.value) return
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
    router.replace({ query })
  },
  { deep: true },
)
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
