import type {
  MediaSummaryDto,
  MediaTagValueDto,
  PostStatus,
  SocialPostSummaryDto,
  TagFilterDto,
} from '@/types/media'

/** Etichette degli stati di un post, al singolare e per i gruppi dell'elenco. */
export const POST_STATUS_LABEL: Record<PostStatus, string> = {
  DRAFT: 'Bozza',
  READY: 'Da pubblicare',
  PUBLISHED: 'Pubblicato',
}

const GROUP_LABEL: Record<PostStatus, string> = {
  DRAFT: 'Bozze',
  READY: 'Da pubblicare',
  PUBLISHED: 'Pubblicati',
}

const STATUS_ORDER: PostStatus[] = ['DRAFT', 'READY', 'PUBLISHED']

export interface PostGroup {
  status: PostStatus
  label: string
  posts: SocialPostSummaryDto[]
}

/** Post raggruppati per stato (bozze, da pubblicare, pubblicati), senza i gruppi vuoti; l'ordine dentro un gruppo resta. */
export function groupPostsByStatus(posts: SocialPostSummaryDto[]): PostGroup[] {
  return STATUS_ORDER.map((status) => ({
    status,
    label: GROUP_LABEL[status],
    posts: posts.filter((p) => p.status === status),
  })).filter((g) => g.posts.length > 0)
}

/** Nuova lista con l'elemento in `index` spostato di `offset` posizioni (ai bordi resta dov'è). */
export function moveItem<T>(list: T[], index: number, offset: number): T[] {
  const target = index + offset
  if (index < 0 || index >= list.length || target < 0 || target >= list.length) return [...list]
  const result = [...list]
  const [item] = result.splice(index, 1)
  result.splice(target, 0, item!)
  return result
}

/**
 * Filtri della galleria per i tag di un post: i valori dello stesso tag stanno in un filtro (OR), tag diversi in
 * filtri separati (AND), come nel pannello dei filtri.
 */
export function tagFiltersOf(tags: MediaTagValueDto[]): TagFilterDto[] {
  const byTag = new Map<string, string[]>()
  for (const tag of tags) byTag.set(tag.tagId, [...(byTag.get(tag.tagId) ?? []), tag.value])
  return [...byTag].map(([tagId, values]) => ({ tagId, values }))
}

const dateFormat = new Intl.DateTimeFormat('it-IT', {
  day: 'numeric',
  month: 'short',
  year: 'numeric',
  timeZone: 'UTC',
})

/** "1 ago 2025" da "2025-08-01" (giorno senza ora: niente fuso). */
export function formatPostDate(day: string): string {
  return dateFormat.format(new Date(`${day}T00:00:00Z`)).replace('.', '')
}

const HISTORY_PREFIX: Record<PostStatus, string> = {
  DRAFT: 'In bozza',
  READY: 'Da pubblicare',
  PUBLISHED: 'Pubblicato',
}

/** Storico del media nei post, una riga per post: "Pubblicato il 1 ago 2025 · Estate". */
export function postHistory(media: MediaSummaryDto): string[] {
  return (media.posts ?? []).map((p) => {
    const when =
      p.publishDate && p.status !== 'DRAFT'
        ? `${HISTORY_PREFIX[p.status]} il ${formatPostDate(p.publishDate)}`
        : HISTORY_PREFIX[p.status]
    return `${when} · ${p.title}`
  })
}

/** Quanti dei media sono già usciti in un post pubblicato (per l'avviso prima di aggiungerli a un post). */
export function publishedCount(media: MediaSummaryDto[]): number {
  return media.filter((m) => (m.posts ?? []).some((p) => p.status === 'PUBLISHED')).length
}
