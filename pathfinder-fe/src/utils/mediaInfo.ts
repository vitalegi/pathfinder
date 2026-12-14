import type { MediaSummaryDto } from '@/types/media'
import type { TagInfo } from '@/stores/tags'

/** Namespace e name del tag che l'ingestion usa per le cartelle (vedi `TagBuilder` in pathfinder-ingestion-java). */
export const ALBUM_NAMESPACE = 'Etichetta'
export const ALBUM_NAME = 'Album'
export const EXIF_NAMESPACE = 'EXIF'

export interface ResolvedTag {
  tagId: string
  namespace: string
  name: string
  value: string
}

export interface TagGroup {
  namespace: string
  tags: ResolvedTag[]
}

const LOCALE = 'it-IT'

/** Risolve i tag compatti del media tramite l'indice dello store; i tagId sconosciuti vengono ignorati. */
export function resolveTags(media: MediaSummaryDto, index: Map<string, TagInfo>): ResolvedTag[] {
  const resolved: ResolvedTag[] = []
  for (const tag of media.tags ?? []) {
    const info = index.get(tag.tagId)
    if (!info) continue
    resolved.push({
      tagId: tag.tagId,
      namespace: info.namespace,
      name: info.name,
      value: tag.value,
    })
  }
  return resolved
}

export function isAlbum(tag: ResolvedTag): boolean {
  return tag.namespace === ALBUM_NAMESPACE && tag.name === ALBUM_NAME
}

export function albums(tags: ResolvedTag[]): string[] {
  return tags.filter(isAlbum).map((t) => t.value)
}

interface ExifField {
  label: string
  format?: (value: string) => string
  /** Già mostrato nella sezione File (dimensioni, formato): non ripeterlo tra i tag. */
  hidden?: boolean
}

const ORIENTATIONS: Record<string, string> = {
  '1': 'Normale',
  '2': 'Specchiata in orizzontale',
  '3': 'Ruotata di 180°',
  '4': 'Specchiata in verticale',
  '5': 'Specchiata e ruotata di 90° antiorari',
  '6': 'Ruotata di 90° orari',
  '7': 'Specchiata e ruotata di 90° orari',
  '8': 'Ruotata di 90° antiorari',
}

function formatNumberWith(suffix = '', prefix = ''): (value: string) => string {
  return (value) => {
    const n = parseNumber(value)
    return n === undefined ? value : `${prefix}${formatDecimal(n)}${suffix}`
  }
}

function formatYesNo(value: string): string {
  const v = value.trim().toLowerCase()
  if (['1', 'true', 'yes', 'on'].includes(v)) return 'Sì'
  if (['0', 'false', 'no', 'off'].includes(v)) return 'No'
  return value
}

/**
 * Campi EXIF prodotti dall'ingestion (`TagBuilder` in pathfinder-ingestion-java, nomi in camelCase
 * secondo `CamelCase`), nell'ordine in cui vanno mostrati. Chiavi in minuscolo.
 */
const EXIF_FIELDS = new Map<string, ExifField>([
  ['make', { label: 'Produttore' }],
  ['model', { label: 'Modello' }],
  ['lensmodel', { label: 'Obiettivo' }],
  ['focallength', { label: 'Lunghezza focale', format: formatNumberWith(' mm') }],
  ['fnumber', { label: 'Apertura', format: formatNumberWith('', 'ƒ/') }],
  ['iso', { label: 'ISO' }],
  ['hdr', { label: 'HDR', format: formatYesNo }],
  ['hdrheadroom', { label: 'Headroom HDR', format: formatNumberWith() }],
  ['gainmapversion', { label: 'Versione gain map' }],
  [
    'imagesize',
    { label: 'Risoluzione originale', format: (v) => v.replace(/x/i, ' × '), hidden: true },
  ],
  ['orientation', { label: 'Orientamento', format: (v) => ORIENTATIONS[v.trim()] ?? v }],
  ['rotation', { label: 'Rotazione', format: formatNumberWith('°') }],
  ['mimetype', { label: 'Tipo MIME', hidden: true }],
])
const EXIF_ORDER = [...EXIF_FIELDS.keys()]

function exifField(tag: ResolvedTag): ExifField | undefined {
  return tag.namespace === EXIF_NAMESPACE ? EXIF_FIELDS.get(tag.name.toLowerCase()) : undefined
}

/** Tag da mostrare all'utente: esclude i campi EXIF che duplicano le informazioni del file. */
export function visibleTags(tags: ResolvedTag[]): ResolvedTag[] {
  return tags.filter((tag) => !exifField(tag)?.hidden)
}

/** Etichetta e valore da mostrare: tradotti per i campi EXIF noti, invariati per gli altri tag. */
export function describeTag(tag: ResolvedTag): { label: string; value: string } {
  const field = exifField(tag)
  if (!field) return { label: tag.name, value: tag.value }
  return { label: field.label, value: field.format ? field.format(tag.value) : tag.value }
}

function compareTags(a: ResolvedTag, b: ResolvedTag): number {
  if (a.namespace === EXIF_NAMESPACE) {
    // EXIF noti nell'ordine di EXIF_FIELDS, poi gli sconosciuti in ordine alfabetico
    const rank = (t: ResolvedTag) => {
      const i = EXIF_ORDER.indexOf(t.name.toLowerCase())
      return i < 0 ? EXIF_ORDER.length : i
    }
    const diff = rank(a) - rank(b)
    if (diff !== 0) return diff
  }
  return a.name.localeCompare(b.name, LOCALE) || a.value.localeCompare(b.value, LOCALE)
}

/** Raggruppa per namespace: album per primi, EXIF per ultimo, gli altri in ordine alfabetico. */
export function groupByNamespace(tags: ResolvedTag[]): TagGroup[] {
  const groups = new Map<string, ResolvedTag[]>()
  for (const tag of tags) {
    const list = groups.get(tag.namespace) ?? []
    list.push(tag)
    groups.set(tag.namespace, list)
  }
  const rank = (ns: string) => (ns === ALBUM_NAMESPACE ? 0 : ns === EXIF_NAMESPACE ? 2 : 1)
  return [...groups.entries()]
    .sort(([a], [b]) => rank(a) - rank(b) || a.localeCompare(b, LOCALE))
    .map(([namespace, list]) => ({ namespace, tags: [...list].sort(compareTags) }))
}

/** Valore di un campo EXIF (il nome è confrontato senza distinguere maiuscole/minuscole). */
export function exifValue(tags: ResolvedTag[], name: string): string | undefined {
  const lower = name.toLowerCase()
  return tags.find((t) => t.namespace === EXIF_NAMESPACE && t.name.toLowerCase() === lower)?.value
}

/** Modello della fotocamera (es. "iPhone 15 Pro"); il produttore solo se manca il modello. */
export function camera(tags: ResolvedTag[]): string | undefined {
  return exifValue(tags, 'model') ?? exifValue(tags, 'make')
}

function parseNumber(value: string | undefined): number | undefined {
  if (value === undefined) return undefined
  const n = Number(value)
  return Number.isFinite(n) ? n : undefined
}

/** Riga breve con i parametri di scatto, es. "ƒ/1,78 · 6,8 mm · ISO 64". */
export function shootingParams(tags: ResolvedTag[]): string | undefined {
  const parts: string[] = []
  const fNumber = parseNumber(exifValue(tags, 'fNumber'))
  if (fNumber !== undefined) parts.push(`ƒ/${formatDecimal(fNumber)}`)
  const focal = parseNumber(exifValue(tags, 'focalLength'))
  if (focal !== undefined) parts.push(`${formatDecimal(focal)} mm`)
  const iso = exifValue(tags, 'iso')
  if (iso) parts.push(`ISO ${iso}`)
  return parts.length > 0 ? parts.join(' · ') : undefined
}

function formatDecimal(n: number): string {
  return n.toLocaleString(LOCALE, { maximumFractionDigits: 2 })
}

function toDate(iso: string | null): Date | null {
  if (!iso) return null
  const d = new Date(iso)
  return Number.isNaN(d.getTime()) ? null : d
}

/** "12 lug 2025, 18:42" */
export function formatShortDateTime(iso: string | null): string | undefined {
  const d = toDate(iso)
  if (!d) return undefined
  const date = d.toLocaleDateString(LOCALE, { day: 'numeric', month: 'short', year: 'numeric' })
  return `${date}, ${formatTime(d)}`
}

/** "12 luglio 2025" */
export function formatLongDate(iso: string | null): string | undefined {
  const d = toDate(iso)
  return d
    ? d.toLocaleDateString(LOCALE, { day: 'numeric', month: 'long', year: 'numeric' })
    : undefined
}

/** "sab, 18:42" */
export function formatWeekdayTime(iso: string | null): string | undefined {
  const d = toDate(iso)
  return d ? `${d.toLocaleDateString(LOCALE, { weekday: 'short' })}, ${formatTime(d)}` : undefined
}

function formatTime(d: Date): string {
  return d.toLocaleTimeString(LOCALE, { hour: '2-digit', minute: '2-digit' })
}

/** Dimensione in unità decimali, come le mostra iOS: "2,4 MB". */
export function formatBytes(bytes: number | null): string | undefined {
  if (bytes === null || bytes < 0) return undefined
  const units = ['B', 'KB', 'MB', 'GB']
  let value = bytes
  let unit = 0
  while (value >= 1000 && unit < units.length - 1) {
    value /= 1000
    unit++
  }
  const digits = unit === 0 || value >= 100 ? 0 : 1
  return `${value.toLocaleString(LOCALE, { maximumFractionDigits: digits })} ${units[unit]}`
}

/** "0:42", "1:02:05" */
export function formatDuration(ms: number | null): string | undefined {
  if (ms === null || ms < 0) return undefined
  const total = Math.round(ms / 1000)
  const h = Math.floor(total / 3600)
  const m = Math.floor((total % 3600) / 60)
  const s = String(total % 60).padStart(2, '0')
  return h > 0 ? `${h}:${String(m).padStart(2, '0')}:${s}` : `${m}:${s}`
}

export function formatDimensions(width: number | null, height: number | null): string | undefined {
  return width && height ? `${width} × ${height}` : undefined
}

export function formatMegapixels(width: number | null, height: number | null): string | undefined {
  if (!width || !height) return undefined
  const mp = (width * height) / 1_000_000
  return `${mp.toLocaleString(LOCALE, { maximumFractionDigits: mp < 10 ? 1 : 0 })} MP`
}

/** Formato leggibile dal content type: "image/jpeg" → "JPEG", "video/quicktime" → "MOV". */
export function formatContentType(contentType: string | null): string | undefined {
  if (!contentType) return undefined
  const subtype = contentType.split('/')[1] ?? contentType
  const aliases: Record<string, string> = {
    quicktime: 'MOV',
    'x-matroska': 'MKV',
    'x-msvideo': 'AVI',
  }
  return (aliases[subtype] ?? subtype).toUpperCase()
}

export function hasCoordinates(media: MediaSummaryDto): boolean {
  return media.gpsLatitude !== null && media.gpsLongitude !== null
}

export function formatCoordinates(media: MediaSummaryDto): string | undefined {
  if (!hasCoordinates(media)) return undefined
  return `${media.gpsLatitude!.toFixed(4)}, ${media.gpsLongitude!.toFixed(4)}`
}

export function formatAltitude(altitude: number | null): string | undefined {
  return altitude === null ? undefined : `${Math.round(altitude).toLocaleString(LOCALE)} m`
}

export function mapsUrl(media: MediaSummaryDto): string | undefined {
  if (!hasCoordinates(media)) return undefined
  return `https://www.google.com/maps/search/?api=1&query=${media.gpsLatitude},${media.gpsLongitude}`
}

/** Riga minima mostrata quando le info sono chiuse: "12 lug 2025, 18:42 · Valmalenco". */
export function summaryLine(media: MediaSummaryDto, tags: ResolvedTag[]): string {
  const parts: string[] = []
  const date = formatShortDateTime(media.takenAt)
  if (date) parts.push(date)
  const albumList = albums(tags)
  if (albumList.length > 0) {
    parts.push(albumList.length > 1 ? `${albumList[0]} +${albumList.length - 1}` : albumList[0]!)
  }
  return parts.length > 0 ? parts.join(' · ') : media.filename
}
