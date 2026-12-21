/**
 * Conversioni tra un istante (ISO UTC) e il valore di un `<input type="datetime-local">` letto come ora di Roma,
 * indipendenti dal fuso del dispositivo.
 */
const ZONE = 'Europe/Rome'

const formatter = new Intl.DateTimeFormat('en-CA', {
  timeZone: ZONE,
  year: 'numeric',
  month: '2-digit',
  day: '2-digit',
  hour: '2-digit',
  minute: '2-digit',
  second: '2-digit',
  hourCycle: 'h23',
})

interface WallClock {
  year: number
  month: number
  day: number
  hour: number
  minute: number
  second: number
}

function wallClock(date: Date): WallClock {
  const parts = Object.fromEntries(formatter.formatToParts(date).map((p) => [p.type, p.value]))
  return {
    year: Number(parts.year),
    month: Number(parts.month),
    day: Number(parts.day),
    hour: Number(parts.hour),
    minute: Number(parts.minute),
    second: Number(parts.second),
  }
}

const pad = (n: number) => String(n).padStart(2, '0')

/** `YYYY-MM-DDTHH:mm` (con i secondi se non sono zero) nell'ora di Roma; stringa vuota senza data. */
export function toRomeLocalInput(iso: string | null): string {
  if (!iso) return ''
  const date = new Date(iso)
  if (Number.isNaN(date.getTime())) return ''
  const c = wallClock(date)
  const base = `${c.year}-${pad(c.month)}-${pad(c.day)}T${pad(c.hour)}:${pad(c.minute)}`
  return c.second ? `${base}:${pad(c.second)}` : base
}

const LOCAL_INPUT = /^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2})(?::(\d{2}))?$/

/** Istante ISO UTC dell'ora di Roma scritta nell'input; null se vuota o non valida. */
export function fromRomeLocalInput(local: string): string | null {
  const match = LOCAL_INPUT.exec(local.trim())
  if (!match) return null
  const [year, month, day, hour, minute, second] = match.slice(1).map((v) => Number(v ?? 0)) as [
    number,
    number,
    number,
    number,
    number,
    number,
  ]
  const asUtc = Date.UTC(year, month - 1, day, hour, minute, second)
  // Primo tentativo con l'offset dell'ora letta come UTC, poi correzione se cade a cavallo del cambio d'ora.
  let instant = asUtc - offset(asUtc)
  instant = asUtc - offset(instant)
  return new Date(instant).toISOString()
}

function offset(instant: number): number {
  const c = wallClock(new Date(instant))
  const wall = Date.UTC(c.year, c.month - 1, c.day, c.hour, c.minute, c.second)
  return wall - Math.floor(instant / 1000) * 1000
}
