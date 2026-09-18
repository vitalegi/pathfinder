<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import PhotoGrid from '@/components/PhotoGrid.vue'
import PhotoViewer from '@/components/PhotoViewer.vue'
import { useMediaStore } from '@/stores/media'
import type { Kind } from '@/types/media'

const props = defineProps<{ mediaId?: string }>()

const route = useRoute()
const router = useRouter()
const mediaStore = useMediaStore()

const selectedIds = ref<string[]>([])

// Bootstrap: se è la prima volta in questa sessione (store vuoto), legge i
// filtri dalla query string e carica la prima pagina. Se lo store ha già
// dati (si torna da un overlay o da un'altra route), non tocca nulla:
// scroll e dati restano quelli di prima, nessun refetch.
onMounted(async () => {
  if (mediaStore.items.length === 0) {
    const sortDir = route.query.sort === 'asc' ? 'asc' : 'desc'
    const type = (route.query.type as Kind | undefined) ?? null
    mediaStore.filters = { tagFilters: [], type, sortDir }
    await mediaStore.fetchNextPage()
  }
})

const currentMedia = computed(() => (props.mediaId ? mediaStore.byId(props.mediaId) : undefined))

const currentIndex = computed(() =>
  props.mediaId ? mediaStore.items.findIndex((m) => m.mediaId === props.mediaId) : -1,
)
const hasPrev = computed(() => currentIndex.value > 0)
const hasNext = computed(
  () => currentIndex.value >= 0 && currentIndex.value < mediaStore.items.length - 1,
)

function toggleSelection(mediaId: string) {
  const index = selectedIds.value.indexOf(mediaId)
  if (index >= 0) {
    selectedIds.value = [...selectedIds.value.slice(0, index), ...selectedIds.value.slice(index + 1)]
  } else {
    selectedIds.value = [...selectedIds.value, mediaId]
  }
}

// Tiene traccia se il viewer è stato aperto da un click nella griglia (in
// questo caso "chiudi" può fare back() in sicurezza) oppure da un link
// diretto/deep-link (in questo caso back() potrebbe uscire dall'app, quindi
// navighiamo esplicitamente alla griglia).
let openedInternally = props.mediaId === undefined

function openPhoto(mediaId: string) {
  if (selectedIds.value.length > 0) {
    toggleSelection(mediaId)
    return
  }
  openedInternally = true
  router.push({ name: 'gallery', params: { mediaId }, query: route.query })
}

function closePhoto() {
  if (openedInternally) {
    router.back()
  } else {
    router.replace({ name: 'gallery', params: {}, query: route.query })
  }
}

async function goToOffset(offset: number) {
  const nextIndex = currentIndex.value + offset
  if (nextIndex < 0) return

  // Se siamo vicini alla fine di quello che abbiamo caricato, carichiamo
  // subito la pagina successiva così "avanti" non resta mai bloccato.
  if (nextIndex >= mediaStore.items.length - 1 && mediaStore.hasMore) {
    await mediaStore.fetchNextPage()
  }

  const target = mediaStore.items[nextIndex]
  if (!target) return

  router.replace({ name: 'gallery', params: { mediaId: target.mediaId }, query: route.query })
}

function loadMore() {
  void mediaStore.fetchNextPage()
}

// Se i filtri cambiano altrove (UI filtri, non ancora implementata), sync
// automatico con la query string per far sopravvivere il F5.
watch(
  () => mediaStore.filters,
  (filters) => {
    const query: Record<string, string> = { ...(route.query as Record<string, string>) }
    query.sort = filters.sortDir
    if (filters.type) query.type = filters.type
    else delete query.type
    router.replace({ query })
  },
  { deep: true },
)
</script>

<template>
  <div class="selection-counter" v-if="selectedIds.length > 0">{{ selectedIds.length }} selezionate</div>

  <PhotoGrid
    v-show="!currentMedia"
    :items="mediaStore.items"
    :selected="selectedIds"
    :loading="mediaStore.loading"
    :has-more="mediaStore.hasMore"
    @open="openPhoto"
    @toggle-selection="toggleSelection"
    @load-more="loadMore"
  />

  <PhotoViewer
    v-if="currentMedia"
    :media="currentMedia"
    :selected="selectedIds"
    :has-prev="hasPrev"
    :has-next="hasNext"
    @close="closePhoto"
    @prev="goToOffset(-1)"
    @next="goToOffset(1)"
    @toggle-selection="toggleSelection(currentMedia.mediaId)"
  />
</template>

<style scoped>
.selection-counter {
  position: sticky;
  top: 0;
  text-align: right;
  padding: 1rem;
  background: white;
  z-index: 100;
}
</style>
