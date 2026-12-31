import { defineStore } from 'pinia'
import { api } from '@/api'
import type { GeoArea, MediaClusterDto } from '@/types/media'
import { defaultFilters, filtersRequest, useMediaStore, type GalleryFilters } from '@/stores/media'
import type { LocationQuery } from 'vue-router'
import {
  filtersFromQuery,
  filtersToQuery,
  hasMapQuery,
  mapViewFromQuery,
  mapViewToQuery,
} from '@/utils/galleryQuery'

/** Zoom della mappa aperta dalla galleria senza una posizione salvata (gruppo arrivato da un link) */
const BACK_ZOOM = 14

export interface MapView {
  center: [number, number]
  zoom: number
  /** Rotazione in gradi, in senso orario dal nord (0 o assente = nord in alto) */
  bearing?: number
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
    /**
     * Filtri e posizione della query string (F5, link, ritorno dalla galleria), se ci sono; altrimenti, alla prima
     * apertura, i filtri della galleria. Mai l'area di un gruppo.
     */
    start(query: LocationQuery | Record<string, string> = {}) {
      if (hasMapQuery(query)) {
        this.filters = { ...filtersFromQuery(query), area: null }
        const view = mapViewFromQuery(query.at)
        if (view) {
          this.view = view
          this.fitted = true
        }
        this.started = true
        return
      }
      if (this.started) return
      this.filters = { ...useMediaStore().filters, area: null }
      this.started = true
    },

    /** Query string della mappa: i suoi filtri e la posizione. */
    query(): Record<string, string> {
      const query = filtersToQuery({ ...this.filters, area: null }, {})
      if (this.view) query.at = mapViewToQuery(this.view)
      return query
    },

    /**
     * Query string per tornare alla mappa dalla galleria. Se la mappa non è mai stata aperta (galleria arrivata da un
     * link con un'area) si torna sull'area, con i filtri della galleria.
     */
    routeQuery(area: GeoArea | null): Record<string, string> {
      if (this.started || !area) return this.query()
      const filters = { ...useMediaStore().filters, area: null }
      const center: [number, number] = [
        (area.minLon + area.maxLon) / 2,
        (area.minLat + area.maxLat) / 2,
      ]
      return { ...filtersToQuery(filters, {}), at: mapViewToQuery({ center, zoom: BACK_ZOOM }) }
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
