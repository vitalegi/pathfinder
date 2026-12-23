import { defineStore } from 'pinia'
import { api } from '@/api'
import type { MediaSummaryDto, PicOfTheDayDto } from '@/types/media'

interface PicOfTheDayState {
  /** Giorno caricato (ISO, a Roma): se l'app resta aperta oltre la mezzanotte, al rientro si ricarica. */
  day: string | null
  /** Un media per giorno, dal più recente. */
  items: MediaSummaryDto[]
  /** Giorno (ISO) in cui è uscito ciascun media: l'intestazione della sua riga. */
  dayByMediaId: Record<string, string>
  /** Sempre false: lo storico arriva in una sola risposta. Serve alla griglia e al viewer. */
  hasMore: boolean
  loading: boolean
  error: string | null
}

/**
 * "Pic of the day": un media al giorno scelto dal backend, uguale per tutti gli utenti, con lo storico
 * dell'ultimo anno. Espone gli stessi campi degli altri store della galleria.
 */
export const usePicOfTheDayStore = defineStore('picOfTheDay', {
  state: (): PicOfTheDayState => ({
    day: null,
    items: [],
    dayByMediaId: {},
    hasMore: false,
    loading: false,
    error: null,
  }),

  getters: {
    byId: (state) => (mediaId: string) => state.items.find((m) => m.mediaId === mediaId),
  },

  actions: {
    /** Carica lo storico fino al giorno dato; se il giorno è già caricato (senza errori) non fa nulla. */
    async loadDay(day: string) {
      if (this.loading || (this.day === day && this.error === null)) return

      this.day = day
      this.loading = true
      this.error = null
      try {
        const history = await api.json<PicOfTheDayDto[]>('/media/pic-of-the-day')
        // Con pochi media lo stesso può uscire in due giorni: griglia e viewer lo vogliono una volta sola
        const dayByMediaId: Record<string, string> = {}
        const items: MediaSummaryDto[] = []
        for (const { day: picDay, media } of history) {
          if (dayByMediaId[media.mediaId]) continue
          dayByMediaId[media.mediaId] = picDay
          items.push(media)
        }
        this.items = items
        this.dayByMediaId = dayByMediaId
      } catch {
        this.items = []
        this.dayByMediaId = {}
        this.error = 'Impossibile caricare il media del giorno'
      } finally {
        this.loading = false
      }
    },

    /** Non ci sono altre pagine. */
    async fetchNextPage() {},
  },
})
