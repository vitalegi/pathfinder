import { defineStore } from 'pinia'
import { api } from '@/api'
import type { MediaSummaryDto, PageResponse } from '@/types/media'
import { emptySearchRequest } from '@/types/media'
import { defaultFilters, filtersRequest, type GalleryFilters } from '@/stores/media'

const PAGE_SIZE = 60

interface SocialState {
  items: MediaSummaryDto[]
  cursor: string | null
  hasMore: boolean
  loading: boolean
  error: string | null
  /** false quando un media viene segnato altrove: la sezione va riletta alla prossima apertura */
  loaded: boolean
  /** true dopo il primo caricamento: da lì i filtri sono quelli dello store, non della query string */
  started: boolean
  /** Filtri del pannello, come nella galleria: "Solo interessanti" non serve, lo sono tutti */
  filters: GalleryFilters
}

/**
 * Sezione "Social", scheda "Interessanti": i media segnati come candidati per i social, dal più recente.
 * Espone gli stessi campi degli altri store della galleria; i filtri sono quelli della galleria.
 */
export const useSocialStore = defineStore('social', {
  state: (): SocialState => ({
    items: [],
    cursor: null,
    hasMore: true,
    loading: false,
    error: null,
    loaded: false,
    started: false,
    filters: defaultFilters(),
  }),

  getters: {
    byId: (state) => (mediaId: string) => state.items.find((m) => m.mediaId === mediaId),
  },

  actions: {
    /** Ricarica dalla prima pagina. */
    async load() {
      this.items = []
      this.cursor = null
      this.hasMore = true
      this.loading = false
      this.started = true
      await this.fetchNextPage()
      this.loaded = true
    },

    /** Applica nuovi filtri e ricarica dalla prima pagina. */
    async setFilters(filters: Partial<GalleryFilters>) {
      this.filters = { ...this.filters, ...filters, interesting: false }
      await this.load()
    },

    async fetchNextPage() {
      if (this.loading || !this.hasMore) return

      this.loading = true
      this.error = null
      try {
        const page = await api.json<PageResponse<MediaSummaryDto>>('/media/search', {
          method: 'POST',
          body: {
            ...emptySearchRequest(),
            ...filtersRequest(this.filters),
            interesting: true,
            cursor: this.cursor,
            pageSize: PAGE_SIZE,
          },
        })
        this.items.push(...page.items)
        this.cursor = page.cursor
        this.hasMore = page.cursor !== null
      } catch {
        this.error = 'Impossibile caricare i media interessanti'
        this.hasMore = false
      } finally {
        this.loading = false
      }
    },
  },
})
