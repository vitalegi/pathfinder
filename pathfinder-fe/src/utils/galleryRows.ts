import type { MediaSummaryDto } from '@/types/media'
import { groupByYear } from '@/utils/onThisDay'

// Le righe virtuali della griglia sono intestazioni (anno, giorno) oppure righe di foto
export interface HeaderRow {
  kind: 'header'
  label: string
}
export interface ItemsRow {
  kind: 'items'
  items: MediaSummaryDto[]
}
export type GridRow = HeaderRow | ItemsRow

export interface RowOptions {
  /** Intestazione per ogni anno di scatto ("Accadde oggi"); i media arrivano già ordinati per data. */
  sectionsByYear?: boolean
  /** Una foto per riga, sotto un'intestazione con il testo dato per ogni media ("Pic of the day"). */
  captions?: Record<string, string>
}

function chunk<T>(arr: T[], size: number): T[][] {
  if (size <= 0) return []
  const result: T[][] = []
  for (let i = 0; i < arr.length; i += size) {
    result.push(arr.slice(i, i + size))
  }
  return result
}

/** Righe della griglia per i media dati. */
export function buildRows(
  items: MediaSummaryDto[],
  columns: number,
  options: RowOptions,
): GridRow[] {
  const { captions, sectionsByYear } = options
  if (captions) {
    return items.flatMap((item): GridRow[] => [
      { kind: 'header', label: captions[item.mediaId] ?? '' },
      { kind: 'items', items: [item] },
    ])
  }
  const toItemRows = (list: MediaSummaryDto[]): GridRow[] =>
    chunk(list, columns).map((row) => ({ kind: 'items', items: row }))
  if (!sectionsByYear) return toItemRows(items)
  return groupByYear(items).flatMap((section): GridRow[] => [
    { kind: 'header', label: String(section.year) },
    ...toItemRows(section.items),
  ])
}
