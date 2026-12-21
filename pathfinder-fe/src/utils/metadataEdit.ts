import type { TagInfo } from '@/stores/tags'
import { EXIF_NAMESPACE, type ResolvedTag } from '@/utils/mediaInfo'
import { fromRomeLocalInput } from '@/utils/romeDateTime'

/** Valore di un tag nel form di modifica: tagId null per un tag che non esiste ancora. */
export interface EditableTag {
  tagId: string | null
  namespace: string
  name: string
  value: string
}

export interface GpsDto {
  latitude: number
  longitude: number
  altitude: number | null
}

export interface MetadataDraft {
  /** valore dell'input datetime-local, ora di Roma */
  takenAt: string
  gps: GpsDto | null
  tags: EditableTag[]
}

/** Corpo di `PUT /media/{id}/metadata`: sostituisce data, posizione e tutti i tag tranne gli EXIF. */
export interface UpdateMediaMetadataRequest {
  takenAt: string
  gps: GpsDto | null
  tags: { tagId: string | null; namespace: string | null; name: string | null; value: string }[]
}

/** Tag modificabili dall'app: tutti tranne gli EXIF, che vengono dal file. */
export function editableTags(tags: ResolvedTag[]): EditableTag[] {
  return tags
    .filter((t) => t.namespace !== EXIF_NAMESPACE)
    .map(({ tagId, namespace, name, value }) => ({ tagId, namespace, name, value }))
}

const normalize = (s: string) => s.trim().toLocaleLowerCase('it-IT')

/** Tag già esistente con quel namespace e name (EXIF escluso), per riusarlo invece di crearne uno nuovo. */
export function findTagId(
  index: Map<string, TagInfo>,
  namespace: string,
  name: string,
): string | null {
  const ns = normalize(namespace)
  const n = normalize(name)
  for (const [tagId, info] of index) {
    if (info.namespace === EXIF_NAMESPACE) continue
    if (normalize(info.namespace) === ns && normalize(info.name) === n) return tagId
  }
  return null
}

/** Latitudine o longitudine scritta a mano (virgola o punto); null se non è un numero entro ±limit. */
export function parseCoordinate(text: string, limit: number): number | null {
  const trimmed = text.trim().replace(',', '.')
  if (trimmed === '') return null
  const value = Number(trimmed)
  if (!Number.isFinite(value) || Math.abs(value) > limit) return null
  return value
}

export function buildMetadataRequest(draft: MetadataDraft): UpdateMediaMetadataRequest | null {
  const takenAt = fromRomeLocalInput(draft.takenAt)
  if (!takenAt) return null

  const seen = new Set<string>()
  const tags: UpdateMediaMetadataRequest['tags'] = []
  for (const tag of draft.tags) {
    const value = tag.value.trim()
    if (!value) continue
    const key = tag.tagId
      ? `${tag.tagId}|${value}`
      : `${normalize(tag.namespace)}|${normalize(tag.name)}|${value}`
    if (seen.has(key)) continue
    seen.add(key)
    tags.push(
      tag.tagId
        ? { tagId: tag.tagId, namespace: null, name: null, value }
        : { tagId: null, namespace: tag.namespace.trim(), name: tag.name.trim(), value },
    )
  }
  return { takenAt, gps: draft.gps, tags }
}
