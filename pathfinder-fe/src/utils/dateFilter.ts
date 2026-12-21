import { APP_TIME_ZONE } from './onThisDay'

const ISO_DATE = /^(\d{4})-(\d{2})-(\d{2})$/

const wallClock = new Intl.DateTimeFormat('en-US', {
  timeZone: APP_TIME_ZONE,
  hourCycle: 'h23',
  year: 'numeric',
  month: 'numeric',
  day: 'numeric',
  hour: 'numeric',
  minute: 'numeric',
  second: 'numeric',
})

/** Data di calendario "AAAA-MM-GG" esistente (filtri della galleria, anche dalla query string). */
export function isIsoDate(value: unknown): value is string {
  if (typeof value !== 'string') return false
  const match = ISO_DATE.exec(value)
  if (!match) return false
  const [year, month, day] = [Number(match[1]), Number(match[2]), Number(match[3])]
  const date = new Date(Date.UTC(year, month - 1, day))
  return (
    date.getUTCFullYear() === year && date.getUTCMonth() === month - 1 && date.getUTCDate() === day
  )
}

/** Differenza in ms tra l'ora di Roma e UTC nell'istante dato. */
function romeOffset(utcMillis: number): number {
  const parts = wallClock.formatToParts(new Date(utcMillis))
  const get = (type: Intl.DateTimeFormatPartTypes) =>
    Number(parts.find((p) => p.type === type)?.value)
  const asUtc = Date.UTC(
    get('year'),
    get('month') - 1,
    get('day'),
    get('hour'),
    get('minute'),
    get('second'),
  )
  return asUtc - Math.floor(utcMillis / 1000) * 1000
}

/** Mezzanotte a Roma del giorno dato, in millisecondi UTC. */
function midnightInRome(year: number, month: number, day: number): number {
  const utc = Date.UTC(year, month - 1, day)
  // Prima stima con l'offset della mezzanotte UTC, poi correzione con quello dell'istante trovato (cambio d'ora)
  const guess = utc - romeOffset(utc)
  return utc - romeOffset(guess)
}

function parse(iso: string): [number, number, number] {
  const [year, month, day] = iso.split('-').map(Number)
  return [year!, month!, day!]
}

/** Inizio del giorno a Roma (istante ISO): limite inferiore del filtro per data. */
export function startOfDayInRome(iso: string): string {
  return new Date(midnightInRome(...parse(iso))).toISOString()
}

/** Ultimo millisecondo del giorno a Roma (istante ISO): limite superiore, incluso, del filtro per data. */
export function endOfDayInRome(iso: string): string {
  const [year, month, day] = parse(iso)
  return new Date(midnightInRome(year, month, day + 1) - 1).toISOString()
}
