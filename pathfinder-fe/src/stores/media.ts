import { defineStore } from 'pinia'
import { apiFetchJson } from '@/apiClient'
import type {
  MediaSearchRequestDto,
  MediaSummaryDto,
  PageResponse,
  TagFilterDto,
} from '@/types/media'
import type { Kind } from '@/types/media'

export interface GalleryFilters {
  tagFilters: TagFilterDto[]
  type: Kind | null
  sortDir: 'asc' | 'desc'
}

interface MediaState {
  items: MediaSummaryDto[]
  cursor: string | null
  hasMore: boolean
  loading: boolean
  error: string | null
  filters: GalleryFilters
}

const DEFAULT_PAGE_SIZE_FIRST_BATCH = 12
const DEFAULT_PAGE_SIZE = 6

function defaultFilters(): GalleryFilters {
  return { tagFilters: [], type: null, sortDir: 'desc' }
}

export const useMediaStore = defineStore('media', {
  state: (): MediaState => ({
    items: [],
    cursor: null,
    hasMore: true,
    loading: false,
    error: null,
    filters: defaultFilters(),
  }),

  getters: {
    byId: (state) => (mediaId: string) => state.items.find((m) => m.mediaId === mediaId),
  },

  actions: {
    /** Applica nuovi filtri e ricarica da zero (usato quando l'utente cambia filtro/ordinamento). */
    async setFilters(filters: Partial<GalleryFilters>) {
      this.filters = { ...this.filters, ...filters }
      this.items = []
      this.cursor = null
      this.hasMore = true
      await this.fetchNextPage()
    },

    /** Carica la pagina successiva (infinite scroll). No-op se già in corso o non ce n'è altra. */
    async fetchNextPage() {
      if (this.loading || !this.hasMore) return

      this.loading = true
      this.error = null

      const request: MediaSearchRequestDto = {
        tagFilters: this.filters.tagFilters.length ? this.filters.tagFilters : null,
        type: this.filters.type,
        takenAfter: null,
        takenBefore: null,
        minWidth: null,
        maxWidth: null,
        minHeight: null,
        maxHeight: null,
        minLat: null,
        maxLat: null,
        minLon: null,
        maxLon: null,
        sortDir: this.filters.sortDir,
        cursor: this.cursor,
        pageSize: this.cursor === null ? DEFAULT_PAGE_SIZE_FIRST_BATCH : DEFAULT_PAGE_SIZE,
      }

      try {
        const page = await apiFetchJson<PageResponse<MediaSummaryDto>>('/api/media/search', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify(request),
        })

        this.items.push(...page.items)
        this.cursor = page.cursor
        this.hasMore = page.cursor !== null
      } catch {
        this.error = 'Impossibile caricare i media'
      } finally {
        this.loading = false
      }
    },

    /** Reset completo (es. al primo mount della galleria in una sessione nuova). */
    reset() {
      this.items = []
      this.cursor = null
      this.hasMore = true
      this.error = null
    },
  },
})
