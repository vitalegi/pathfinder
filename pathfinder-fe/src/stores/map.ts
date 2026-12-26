import { defineStore } from 'pinia'
import { api } from '@/api'
import type { GeoArea, MediaClusterDto } from '@/types/media'
import { defaultFilters, filtersRequest, useMediaStore, type GalleryFilters } from '@/stores/media'

export interface MapView {
  center: [number, number]
  zoom: number
}

interface MapState {
  /** Filtri della mappa: alla prima apertura quelli della galleria, poi indipendenti (senza area) */
  filters: GalleryFilters
  started: boolean
  clusters: MediaClusterDto[]
  loading: boolean
  error: string | null
  /** Posizione della mappa da ritrovare tornando sulla sezione (es. dopo aver aperto un gruppo) */
  view: MapView | null
  /** La prima volta la mappa si adatta a tutti i gruppi */
  fitted: boolean
  lastArea: GeoArea | null
  lastZoom: number
  /** Numero dell'ultima richiesta: le risposte più vecchie si ignorano */
  requestSeq: number
}

/** Sezione "Mappa" (issue #67): gruppi dei media dell'area visibile, al massimo 50. */
export const useMapStore = defineStore('map', {
  state: (): MapState => ({
    filters: defaultFilters(),
    started: false,
    clusters: [],
    loading: false,
    error: null,
    view: null,
    fitted: false,
    lastArea: null,
    lastZoom: 0,
    requestSeq: 0,
  }),

  actions: {
    /** Alla prima apertura prende i filtri della galleria, senza l'area di un gruppo. */
    start() {
      if (this.started) return
      this.filters = { ...useMediaStore().filters, area: null }
      this.started = true
    },

    async setFilters(filters: GalleryFilters) {
      this.filters = { ...filters, area: null }
      if (this.lastArea) await this.loadClusters(this.lastArea, this.lastZoom)
    },

    async loadClusters(area: GeoArea, zoom: number) {
      this.lastArea = area
      this.lastZoom = zoom
      const seq = ++this.requestSeq
      this.loading = true
      this.error = null
      const f = filtersRequest(this.filters)
      try {
        const clusters = await api.json<MediaClusterDto[]>('/media/map', {
          method: 'POST',
          body: {
            tagFilters: f.tagFilters,
            kinds: f.kinds,
            takenAfter: f.takenAfter,
            takenBefore: f.takenBefore,
            interesting: f.interesting,
            post: f.post,
            ...area,
            zoom: Math.max(0, Math.floor(zoom)),
          },
        })
        if (seq === this.requestSeq) this.clusters = clusters
      } catch {
        if (seq === this.requestSeq) this.error = 'Impossibile caricare la mappa'
      } finally {
        if (seq === this.requestSeq) this.loading = false
      }
    },
  },
})
