import type { MediaSummaryDto } from '@/types/media'

const dateFormatter = new Intl.DateTimeFormat('it-IT', {
  timeZone: 'UTC',
  day: 'numeric',
  month: 'long',
  year: 'numeric',
})
const weekdayFormatter = new Intl.DateTimeFormat('it-IT', { timeZone: 'UTC', weekday: 'long' })

function utcDate(isoDay: string): Date {
  return new Date(`${isoDay}T00:00:00Z`)
}

/** Intestazione del giorno di una "Pic of the day": "Oggi · …", "Ieri · …", altrimenti con il giorno della settimana. */
export function formatPicDay(day: string, today: string): string {
  const date = utcDate(day)
  const full = dateFormatter.format(date)
  if (day === today) return `Oggi · ${full}`
  const yesterday = new Date(utcDate(today).getTime() - 24 * 60 * 60 * 1000)
  if (date.getTime() === yesterday.getTime()) return `Ieri · ${full}`
  return `${weekdayFormatter.format(date)} ${full}`
}

/** Rapporto altezza/larghezza ammesso: da 1:2 (panorami) a 5:4 (le verticali si tagliano in 4:5). */
const MIN_RATIO = 0.5
const MAX_RATIO = 1.25

/** Altezza della foto in una colonna larga `width`: le sue proporzioni entro i limiti, quadrata se non si conoscono. */
export function photoHeight(media: MediaSummaryDto, width: number): number {
  const ratio = media.width && media.height ? media.height / media.width : 1
  return Math.round(width * Math.min(MAX_RATIO, Math.max(MIN_RATIO, ratio)))
}
