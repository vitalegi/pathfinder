import { api } from '@/api'
import { useMediaStore } from '@/stores/media'
import { useOnThisDayStore } from '@/stores/onThisDay'
import { usePicsOfTheDayStore } from '@/stores/picsOfTheDay'
import { useTrashStore } from '@/stores/trash'
import type { MediaSummaryDto } from '@/types/media'

function without(items: MediaSummaryDto[], mediaIds: string[]): MediaSummaryDto[] {
  const removed = new Set(mediaIds)
  return items.filter((m) => !removed.has(m.mediaId))
}

/** Sposta i media nel Cestino e li toglie dalle sezioni già caricate. */
export async function deleteMedia(mediaIds: string[]): Promise<void> {
  if (mediaIds.length === 0) return
  await api.json('/media/delete', { method: 'POST', body: mediaIds })

  const gallery = useMediaStore()
  const onThisDay = useOnThisDayStore()
  const picsOfTheDay = usePicsOfTheDayStore()
  gallery.items = without(gallery.items, mediaIds)
  onThisDay.items = without(onThisDay.items, mediaIds)
  picsOfTheDay.items = without(picsOfTheDay.items, mediaIds)
  useTrashStore().loaded = false
}

/** Toglie i media dal Cestino; le sezioni si ricaricano alla prossima apertura, così li mostrano di nuovo. */
export async function restoreMedia(mediaIds: string[]): Promise<void> {
  if (mediaIds.length === 0) return
  await api.json('/media/restore', { method: 'POST', body: mediaIds })

  const trash = useTrashStore()
  trash.items = without(trash.items, mediaIds)
  useMediaStore().reset()
  useOnThisDayStore().day = null
  usePicsOfTheDayStore().day = null
}

/** Elimina definitivamente i media (solo quelli nel Cestino). */
export async function purgeMedia(mediaIds: string[]): Promise<void> {
  if (mediaIds.length === 0) return
  await api.json('/media/purge', { method: 'POST', body: mediaIds })

  const trash = useTrashStore()
  trash.items = without(trash.items, mediaIds)
}
