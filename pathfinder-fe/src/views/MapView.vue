<template>
  <div class="map-page">
    <GalleryToolbar
      :selection-mode="false"
      :selectable="false"
      title="Mappa"
      @open-filters="filtersOpen = true"
    />
    <div class="map-area">
      <div ref="mapEl" class="map-canvas" data-test="map" />
      <p v-if="mapStore.error" class="map-status map-status--error">{{ mapStore.error }}</p>
      <p v-else-if="mapStore.loading" class="map-status">Caricamento…</p>
    </div>
  </div>

  <FilterSheet
    v-model:visible="filtersOpen"
    :tag-filters="mapStore.filters.tagFilters"
    :sort-dir="mapStore.filters.sortDir"
    :kind="mapStore.filters.kind"
    :taken-from="mapStore.filters.takenFrom"
    :taken-to="mapStore.filters.takenTo"
    :interesting="mapStore.filters.interesting"
    :post="mapStore.filters.post"
    :can-social="session.can('MANAGE_SOCIAL')"
    @apply="(payload: FilterPayload) => void mapStore.setFilters(payload)"
  />
</template>

<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import GalleryToolbar from '@/components/GalleryToolbar.vue'
import FilterSheet from '@/components/FilterSheet.vue'
import { useMapStore } from '@/stores/map'
import { useMediaStore } from '@/stores/media'
import { useSessionStore } from '@/stores/session'
import type { FilterPayload, MediaClusterDto } from '@/types/media'
import { clusterArea, unionArea } from '@/utils/mapGeometry'
import { createMediaMap, type MediaMap } from '@/utils/mediaMap'
import { filtersToQuery } from '@/utils/galleryQuery'

/**
 * Sezione "Mappa" (issue #67): al massimo 50 gruppi dei media dell'area visibile, con i filtri della galleria.
 * Tap, pressione prolungata o doppio click su un gruppo: la galleria su quei media. Zoom e trascinamento sono di
 * MapLibre. Filtri e posizione stanno nella query string (`at`), così F5, un link e il ritorno dalla galleria
 * riaprono la stessa vista.
 */
const mapStore = useMapStore()
const mediaStore = useMediaStore()
const session = useSessionStore()
const router = useRouter()
const route = useRoute()

const mapEl = ref<HTMLElement | null>(null)
const filtersOpen = ref(false)
let mediaMap: MediaMap | null = null
let unmounted = false
// Aprendo la galleria non si riscrive più la query string della mappa (annullerebbe la navigazione)
let leaving = false
let themeObserver: MutationObserver | null = null

const isDark = () => document.documentElement.classList.contains('dark')

onMounted(async () => {
  mapStore.start(route.query)
  const created = await createMediaMap(mapEl.value!, {
    dark: isDark(),
    view: mapStore.view,
    onMoveEnd: (area, zoom) => {
      if (mediaMap) mapStore.view = mediaMap.view()
      syncQuery()
      void mapStore.loadClusters(area, zoom)
    },
  })
  if (unmounted) {
    created.destroy()
    return
  }
  mediaMap = created
  // Alla prima apertura la mappa parte dal mondo intero e poi si adatta ai gruppi
  if (mapStore.view) mapStore.fitted = true
  mapStore.view = created.view()
  syncQuery()
  showClusters(mapStore.clusters)
  themeObserver = new MutationObserver(() => mediaMap?.setDark(isDark()))
  themeObserver.observe(document.documentElement, { attributes: true, attributeFilter: ['class'] })
})

onBeforeUnmount(() => {
  unmounted = true
  themeObserver?.disconnect()
  if (mediaMap) {
    mapStore.view = mediaMap.view()
    mediaMap.destroy()
    mediaMap = null
  }
})

watch(
  () => mapStore.clusters,
  (clusters) => showClusters(clusters),
)

watch(
  () => mapStore.filters,
  () => syncQuery(),
  { deep: true },
)

function syncQuery() {
  if (unmounted || leaving || route.name !== 'map') return
  void router.replace({ query: mapStore.query() })
}

function showClusters(clusters: MediaClusterDto[]) {
  if (!mediaMap) return
  mediaMap.setClusters(clusters, { onTap: openGallery, onOpen: openGallery })
  const all = unionArea(clusters)
  if (!mapStore.fitted && all) {
    mapStore.fitted = true
    mediaMap.fitArea(all)
  }
}

/** La galleria con i filtri della mappa e l'area del gruppo: mostra esattamente i suoi media. */
function openGallery(cluster: MediaClusterDto) {
  const filters = { ...mapStore.filters, area: clusterArea(cluster) }
  leaving = true
  mediaStore.reset()
  mediaStore.filters = filters
  void router.push({ name: 'home', query: filtersToQuery(filters, {}) })
}
</script>

<style scoped>
.map-page {
  display: flex;
  flex-direction: column;
  height: calc(100dvh - 2rem);
}

.map-area {
  position: relative;
  flex: 1;
  min-height: 0;
}

.map-canvas {
  position: absolute;
  inset: 0;
}

.map-status {
  position: absolute;
  top: 0.5rem;
  left: 50%;
  transform: translateX(-50%);
  padding: 0.25rem 0.75rem;
  border-radius: 999px;
  background: var(--ui-bg-elevated);
  color: var(--ui-text-muted);
  font-size: 0.8125rem;
  box-shadow: 0 1px 4px rgb(0 0 0 / 0.2);
  pointer-events: none;
}

.map-status--error {
  color: var(--ui-error);
}
</style>

<style>
/* Attribuzione delle mappe (obbligatoria) con i colori del tema */
.map-canvas .maplibregl-ctrl-attrib {
  background: var(--ui-bg-elevated);
  color: var(--ui-text-muted);
}

.map-canvas .maplibregl-ctrl-attrib a {
  color: var(--ui-text-muted);
}

.dark .map-canvas .maplibregl-ctrl-attrib-button {
  filter: invert(1);
}

/* Segnaposto creati da MapLibre fuori dal template: stili non scoped, prefisso media-map- */
.media-map-marker {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 999px;
  border: 2px solid var(--ui-bg);
  background: var(--ui-primary);
  color: var(--ui-bg);
  font-weight: 600;
  font-size: 0.8125rem;
  box-shadow: 0 1px 4px rgb(0 0 0 / 0.35);
  cursor: pointer;
  touch-action: none;
  user-select: none;
  -webkit-touch-callout: none;
}

.media-map-marker--cover {
  width: 56px;
  height: 56px;
  background: var(--ui-bg-elevated);
}

.media-map-marker--cover img {
  width: 100%;
  height: 100%;
  border-radius: 999px;
  object-fit: cover;
  pointer-events: none;
}

.media-map-marker--cover .media-map-count {
  position: absolute;
  top: -6px;
  right: -6px;
  min-width: 1.375rem;
  padding: 0 0.3rem;
  border-radius: 999px;
  border: 2px solid var(--ui-bg);
  background: var(--ui-primary);
  color: var(--ui-bg);
  font-size: 0.6875rem;
  line-height: 1.125rem;
  text-align: center;
}
</style>
