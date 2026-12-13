import { defineStore } from 'pinia'
import { api } from '@/api'
import type { MediaSummaryDto } from '@/types/media'

interface PicsOfTheDayState {
  /** Giorno caricato (ISO, a Roma): se l'app resta aperta oltre la mezzanotte, al rientro si ricarica. */
  day: string | null
  items: MediaSummaryDto[]
  /** Sempre false: i media del giorno arrivano in una sola risposta. Serve alla griglia e al viewer. */
  hasMore: boolean
  loading: boolean
  error: string | null
}

/**
 * "Pics of the day": i media del giorno scelti dal backend, uguali per tutti gli utenti, nell'ordine in cui sono
 * stati scelti. Espone gli stessi campi degli altri store della galleria.
 */
export const usePicsOfTheDayStore = defineStore('picsOfTheDay', {
  state: (): PicsOfTheDayState => ({
    day: null,
    items: [],
    hasMore: false,
    loading: false,
    error: null,
  }),

  getters: {
    byId: (state) => (mediaId: string) => state.items.find((m) => m.mediaId === mediaId),
  },

  actions: {
    /** Carica i media del giorno; se il giorno è già caricato (senza errori) non fa nulla. */
    async loadDay(day: string) {
      if (this.loading || (this.day === day && this.error === null)) return

      this.day = day
      this.loading = true
      this.error = null
      try {
        this.items = await api.json<MediaSummaryDto[]>('/media/pics-of-the-day')
      } catch {
        this.items = []
        this.error = 'Impossibile caricare i media del giorno'
      } finally {
        this.loading = false
      }
    },

    /** Non ci sono altre pagine. */
    async fetchNextPage() {},
  },
})
