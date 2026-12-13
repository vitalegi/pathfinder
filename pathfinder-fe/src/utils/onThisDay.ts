import type { MediaSummaryDto } from '@/types/media'

/** Fuso dei confronti per giorno: lo stesso del backend (AppZone), così "oggi" coincide per tutti. */
export const APP_TIME_ZONE = 'Europe/Rome'

export interface MonthDay {
  month: number
  day: number
}

export interface YearSection {
  year: number
  items: MediaSummaryDto[]
}

const partsFormatter = new Intl.DateTimeFormat('en-US', {
  timeZone: APP_TIME_ZONE,
  year: 'numeric',
  month: 'numeric',
  day: 'numeric',
})

function partsInRome(date: Date): { year: number; month: number; day: number } {
  const parts = partsFormatter.formatToParts(date)
  const get = (type: Intl.DateTimeFormatPartTypes) =>
    Number(parts.find((p) => p.type === type)?.value)
  return { year: get('year'), month: get('month'), day: get('day') }
}

/** Giorno e mese di calendario a Roma per l'istante dato. */
export function dayInRome(date: Date): MonthDay {
  const { month, day } = partsInRome(date)
  return { month, day }
}

/** Data di calendario a Roma in formato ISO ("2026-12-13"): identifica il giorno dei "Pics of the day". */
export function dateKeyInRome(date: Date): string {
  const { year, month, day } = partsInRome(date)
  return `${year}-${String(month).padStart(2, '0')}-${String(day).padStart(2, '0')}`
}

/** Anno di scatto a Roma (un media della notte di Capodanno in UTC può essere dell'anno dopo). */
export function yearInRome(takenAt: string): number {
  return partsInRome(new Date(takenAt)).year
}

const labelFormatter = new Intl.DateTimeFormat('it-IT', {
  timeZone: 'UTC',
  day: 'numeric',
  month: 'long',
})

/** "13 dicembre". L'anno 2000 è bisestile, quindi anche il 29 febbraio ha un'etichetta. */
export function formatDayLabel({ month, day }: MonthDay): string {
  return labelFormatter.format(new Date(Date.UTC(2000, month - 1, day)))
}

/** Sezioni per anno, nell'ordine in cui arrivano i media (già ordinati per data). */
export function groupByYear(items: MediaSummaryDto[]): YearSection[] {
  const sections: YearSection[] = []
  for (const item of items) {
    if (!item.takenAt) continue
    const year = yearInRome(item.takenAt)
    const last = sections[sections.length - 1]
    if (last && last.year === year) last.items.push(item)
    else sections.push({ year, items: [item] })
  }
  return sections
}
