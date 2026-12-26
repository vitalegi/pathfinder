import { defineStore } from 'pinia'
import { api } from '@/api'
import type {
  MediaSearchRequestDto,
  MediaSummaryDto,
  PageResponse,
  TagFilterDto,
} from '@/types/media'
import type { GeoArea, Kind, PostFilter } from '@/types/media'
import { emptySearchRequest } from '@/types/media'
import { endOfDayInRome, startOfDayInRome } from '@/utils/dateFilter'

export interface GalleryFilters {
  tagFilters: TagFilterDto[]
  kind: Kind[]
  sortDir: 'asc' | 'desc'
  /** Primo giorno di scatto incluso ("AAAA-MM-GG", giorno di Roma), null = nessun limite */
  takenFrom: string | null
  /** Ultimo giorno di scatto incluso ("AAAA-MM-GG", giorno di Roma), null = nessun limite */
  takenTo: string | null
  /** Solo i media "interessanti" per i social (con il permesso MANAGE_SOCIAL) */
  interesting: boolean
  /** Post per i social in cui compare il media, null = nessun filtro */
  post: PostFilter | null
  /** Area scelta sulla mappa (si apre un gruppo), null = nessuna */
  area: GeoArea | null
}

interface MediaState {
  items: MediaSummaryDto[]
  cursor: string | null
  hasMore: boolean
  loading: boolean
  error: string | null
  filters: GalleryFilters
}

export const DEFAULT_PAGE_SIZE_FIRST_BATCH = 12
export const DEFAULT_PAGE_SIZE = 6

export function defaultFilters(): GalleryFilters {
  return {
    tagFilters: [],
    kind: [],
    sortDir: 'desc',
    takenFrom: null,
    takenTo: null,
    interesting: false,
    post: null,
    area: null,
  }
}

/** Parte della richiesta di ricerca che dipende dai filtri (pannello dei filtri, query string). */
export function filtersRequest(filters: GalleryFilters): Partial<MediaSearchRequestDto> {
  return {
    tagFilters: filters.tagFilters.length ? filters.tagFilters : null,
    kinds: filters.kind,
    sortDir: filters.sortDir,
    takenAfter: filters.takenFrom ? startOfDayInRome(filters.takenFrom) : null,
    takenBefore: filters.takenTo ? endOfDayInRome(filters.takenTo) : null,
    interesting: filters.interesting ? true : null,
    post: filters.post,
    minLat: filters.area?.minLat ?? null,
    maxLat: filters.area?.maxLat ?? null,
    minLon: filters.area?.minLon ?? null,
    maxLon: filters.area?.maxLon ?? null,
  }
}

/** Parte della richiesta di ricerca che dipende dai filtri (pannello dei filtri, query string). */
export function filtersRequest(filters: GalleryFilters): Partial<MediaSearchRequestDto> {
  return {
    tagFilters: filters.tagFilters.length ? filters.tagFilters : null,
    kinds: filters.kind,
    sortDir: filters.sortDir,
    takenAfter: filters.takenFrom ? startOfDayInRome(filters.takenFrom) : null,
    takenBefore: filters.takenTo ? endOfDayInRome(filters.takenTo) : null,
    interesting: filters.interesting ? true : null,
    post: filters.post,
  }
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
        ...emptySearchRequest(),
        ...filtersRequest(this.filters),
        cursor: this.cursor,
        pageSize: this.cursor === null ? DEFAULT_PAGE_SIZE_FIRST_BATCH : DEFAULT_PAGE_SIZE,
      }

      try {
        const page = await api.json<PageResponse<MediaSummaryDto>>('/media/search', {
          method: 'POST',
          body: request,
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
