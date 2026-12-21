import { defineStore } from 'pinia'
import { api } from '@/api'
import type { MediaSummaryDto, PageResponse } from '@/types/media'

const PAGE_SIZE = 60

interface TrashState {
  items: MediaSummaryDto[]
  cursor: string | null
  hasMore: boolean
  loading: boolean
  error: string | null
  /** false dopo un'eliminazione: il Cestino va riletto alla prossima apertura */
  loaded: boolean
}

/**
 * Cestino: media eliminati, dall'ultimo eliminato (`deletedAt`). Si rilegge a ogni apertura, perché il backend
 * elimina definitivamente quelli più vecchi di 30 giorni. Espone gli stessi campi degli altri store della galleria.
 */
export const useTrashStore = defineStore('trash', {
  state: (): TrashState => ({
    items: [],
    cursor: null,
    hasMore: true,
    loading: false,
    error: null,
    loaded: false,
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
      await this.fetchNextPage()
      this.loaded = true
    },

    async fetchNextPage() {
      if (this.loading || !this.hasMore) return

      this.loading = true
      this.error = null
      const query = new URLSearchParams({ pageSize: String(PAGE_SIZE) })
      if (this.cursor) query.set('cursor', this.cursor)
      try {
        const page = await api.json<PageResponse<MediaSummaryDto>>(`/media/trash?${query}`)
        this.items.push(...page.items)
        this.cursor = page.cursor
        this.hasMore = page.cursor !== null
      } catch {
        this.error = 'Impossibile caricare il Cestino'
        this.hasMore = false
      } finally {
        this.loading = false
      }
    },
  },
})
