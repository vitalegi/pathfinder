import { defineStore } from 'pinia'
import { api } from '@/api'
import { emptySearchRequest } from '@/types/media'
import type { MediaSearchRequestDto, MediaSummaryDto, PageResponse } from '@/types/media'
import type { MonthDay } from '@/utils/onThisDay'
import { DEFAULT_PAGE_SIZE, DEFAULT_PAGE_SIZE_FIRST_BATCH } from '@/stores/media'

interface OnThisDayState {
  /** Giorno caricato: se l'app resta aperta oltre la mezzanotte, al rientro si ricarica. */
  day: MonthDay | null
  items: MediaSummaryDto[]
  cursor: string | null
  hasMore: boolean
  loading: boolean
  error: string | null
}

/**
 * "Accadde oggi": media scattati nello stesso giorno e mese di oggi, in qualunque anno, dal più recente.
 * Stessa paginazione a cursore della galleria, senza filtri.
 */
export const useOnThisDayStore = defineStore('onThisDay', {
  state: (): OnThisDayState => ({
    day: null,
    items: [],
    cursor: null,
    hasMore: true,
    loading: false,
    error: null,
  }),

  getters: {
    byId: (state) => (mediaId: string) => state.items.find((m) => m.mediaId === mediaId),
  },

  actions: {
    /** Carica la prima pagina del giorno; se il giorno è già quello caricato non fa nulla. */
    async loadDay(day: MonthDay) {
      if (this.day && this.day.month === day.month && this.day.day === day.day) return
      this.day = day
      this.items = []
      this.cursor = null
      this.hasMore = true
      this.error = null
      await this.fetchNextPage()
    },

    async fetchNextPage() {
      if (!this.day || this.loading || !this.hasMore) return

      this.loading = true
      this.error = null
      const request: MediaSearchRequestDto = {
        ...emptySearchRequest(),
        sortDir: 'desc',
        cursor: this.cursor,
        pageSize: this.cursor === null ? DEFAULT_PAGE_SIZE_FIRST_BATCH : DEFAULT_PAGE_SIZE,
        takenMonth: this.day.month,
        takenDay: this.day.day,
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
  },
})
