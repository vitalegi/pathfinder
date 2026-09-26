import { ref } from 'vue'
import { downloadMedia } from '@/services/mediaDownload'

/**
 * Stesso pattern loading/error try-catch-finally usato in useMediaStore.fetchNextPage,
 * ma qui come composable a sé stante: il download non fa parte dello stato paginato
 * della galleria, è un'azione puntuale sulla selezione corrente.
 */
export function useMediaDownload() {
  const downloading = ref(false)
  const error = ref<string | null>(null)

  async function download(mediaIds: string[]) {
    if (downloading.value) return
    downloading.value = true
    error.value = null
    try {
      await downloadMedia(mediaIds)
    } catch {
      error.value = 'Impossibile scaricare i media selezionati'
    } finally {
      downloading.value = false
    }
  }

  return { downloading, error, download }
}
