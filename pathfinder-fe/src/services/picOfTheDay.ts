import { api } from '@/api'
import type { MediaSummaryDto } from '@/types/media'

/** Media del giorno, scelto dal backend; null se non c'è ancora nessun media (204). */
export async function fetchPicOfTheDay(): Promise<MediaSummaryDto | null> {
  const media = await api.json<MediaSummaryDto | undefined>('/media/pic-of-the-day')
  return media ?? null
}
