import { defineStore } from 'pinia'
import { api } from '@/api'
import type { MediaSummaryDto } from '@/types/media'

/** Tentativi per trovare un media non ancora uscito in questa visita, prima di considerare finita la libreria. */
export const MAX_ATTEMPTS = 3

interface LuckyState {
  /** Media usciti in questa visita, nell'ordine: lo swipe indietro li ripercorre. L'ultimo è già pronto per lo swipe avanti. */
  items: MediaSummaryDto[]
  /** False quando non si trovano altri media (libreria vuota o già vista tutta). */
  hasMore: boolean
  loading: boolean
  error: string | null
}

/**
 * "Mi sento fortunato": media a caso dal backend, uno dopo l'altro. Espone gli stessi campi degli altri store della
 * galleria: la "pagina successiva" è un nuovo media a caso.
 */
export const useLuckyStore = defineStore('lucky', {
  state: (): LuckyState => ({
    items: [],
    hasMore: true,
    loading: false,
    error: null,
  }),

  getters: {
    byId: (state) => (mediaId: string) => state.items.find((m) => m.mediaId === mediaId),
  },

  actions: {
    /**
     * Nuova visita: parte dal media del link (se esiste ancora) o da uno a caso, e prepara il successivo.
     * Restituisce l'id del primo media, null se non ce ne sono.
     */
    async start(mediaId?: string): Promise<string | null> {
      this.items = []
      this.hasMore = true
      this.error = null
      if (mediaId) {
        try {
          this.items = [await api.json<MediaSummaryDto>(`/media/${encodeURIComponent(mediaId)}`)]
        } catch {
          // Media eliminato o link sbagliato: si parte da uno a caso
        }
      }
      if (this.items.length === 0) await this.fetchNextPage()
      const first = this.items[0]?.mediaId ?? null
      if (first) await this.fetchNextPage()
      return first
    },

    /** Aggiunge un media a caso non ancora uscito in questa visita. */
    async fetchNextPage() {
      if (this.loading || !this.hasMore) return
      this.loading = true
      try {
        for (let attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
          const media = await api.json<MediaSummaryDto | undefined>('/media/random')
          if (!media) break
          if (!this.byId(media.mediaId)) {
            this.items = [...this.items, media]
            return
          }
        }
        this.hasMore = false
      } catch {
        this.error = 'Impossibile caricare un media a caso'
      } finally {
        this.loading = false
      }
    },
  },
})
