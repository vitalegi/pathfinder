import { api } from '@/api'
import { useMediaStore } from '@/stores/media'
import { useOnThisDayStore } from '@/stores/onThisDay'
import { usePicOfTheDayStore } from '@/stores/picOfTheDay'
import { useLuckyStore } from '@/stores/lucky'
import { useSocialStore } from '@/stores/social'
import type { MediaSummaryDto } from '@/types/media'

function withMark(items: MediaSummaryDto[], mediaIds: Set<string>, interesting: boolean) {
  return items.map((m) => (mediaIds.has(m.mediaId) ? { ...m, interesting } : m))
}

/**
 * Segna i media come "interessanti" per i social (o toglie il segno) e aggiorna le sezioni già caricate. Senza il
 * segno un media esce subito dalla sezione "Social"; con il segno ci entra alla prossima apertura.
 */
export async function setInteresting(mediaIds: string[], interesting: boolean): Promise<void> {
  if (mediaIds.length === 0) return
  await api.json(`/media/interesting/${interesting ? 'add' : 'remove'}`, {
    method: 'POST',
    body: mediaIds,
  })

  const ids = new Set(mediaIds)
  for (const store of [
    useMediaStore(),
    useOnThisDayStore(),
    usePicOfTheDayStore(),
    useLuckyStore(),
  ]) {
    store.items = withMark(store.items, ids, interesting)
  }
  const social = useSocialStore()
  if (interesting) social.loaded = false
  else social.items = social.items.filter((m) => !ids.has(m.mediaId))
}
