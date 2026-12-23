import { api } from '@/api'
import { useMediaStore } from '@/stores/media'
import { useOnThisDayStore } from '@/stores/onThisDay'
import { usePicOfTheDayStore } from '@/stores/picOfTheDay'
import { useLuckyStore } from '@/stores/lucky'
import { useSocialStore } from '@/stores/social'
import { useTagsStore } from '@/stores/tags'
import type { MediaSummaryDto } from '@/types/media'
import type { UpdateMediaMetadataRequest } from '@/utils/metadataEdit'

function replace(items: MediaSummaryDto[], updated: MediaSummaryDto): MediaSummaryDto[] {
  return items.map((m) => (m.mediaId === updated.mediaId ? updated : m))
}

/**
 * Salva data, posizione e tag del media e lo aggiorna nelle sezioni già caricate. L'ordine delle griglie non
 * cambia finché non si ricaricano. I tag si rileggono per risolvere i tag e i valori nuovi.
 */
export async function updateMediaMetadata(
  mediaId: string,
  request: UpdateMediaMetadataRequest,
): Promise<MediaSummaryDto> {
  const updated = await api.json<MediaSummaryDto>(
    `/media/${encodeURIComponent(mediaId)}/metadata`,
    {
      method: 'PUT',
      body: request,
    },
  )

  const gallery = useMediaStore()
  const onThisDay = useOnThisDayStore()
  const picOfTheDay = usePicOfTheDayStore()
  gallery.items = replace(gallery.items, updated)
  onThisDay.items = replace(onThisDay.items, updated)
  picOfTheDay.items = replace(picOfTheDay.items, updated)
  const lucky = useLuckyStore()
  lucky.items = replace(lucky.items, updated)
  const social = useSocialStore()
  social.items = replace(social.items, updated)

  await useTagsStore().fetchTags(true)
  return updated
}
