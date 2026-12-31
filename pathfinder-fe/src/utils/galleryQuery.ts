import type { LocationQuery } from 'vue-router'
import { defaultFilters, type GalleryFilters } from '@/stores/media'
import type { GeoArea, Kind, PostFilter, TagFilterDto } from '@/types/media'
import type { MapView } from '@/stores/map'
import { isIsoDate } from '@/utils/dateFilter'

/**
 * Filtri della galleria nella query string, così sopravvivono a un F5 e si possono aprire da un link (la mappa apre
 * la galleria su un gruppo con `area`). I valori malformati (es. modificati a mano) si ignorano.
 */
export function filtersFromQuery(query: LocationQuery | Record<string, string>): GalleryFilters {
  return {
    ...defaultFilters(),
    sortDir: query.sort === 'asc' ? 'asc' : 'desc',
    kind: parseJsonArray(query.kind) as Kind[],
    tagFilters: parseJsonArray(query.tags) as TagFilterDto[],
    takenFrom: isIsoDate(query.from) ? query.from : null,
    takenTo: isIsoDate(query.to) ? query.to : null,
    interesting: query.interesting === '1',
    post: parsePostFilter(query.post),
    area: parseArea(query.area),
  }
}

/** Query string con i filtri indicati: tiene le altre chiavi di `base` e toglie i filtri non impostati. */
export function filtersToQuery(
  filters: GalleryFilters,
  base: Record<string, string>,
): Record<string, string> {
  const query: Record<string, string> = { ...base }
  query.sort = filters.sortDir
  set(query, 'tags', filters.tagFilters.length > 0 ? JSON.stringify(filters.tagFilters) : null)
  set(query, 'kind', filters.kind.length > 0 ? JSON.stringify(filters.kind) : null)
  set(query, 'from', filters.takenFrom)
  set(query, 'to', filters.takenTo)
  set(query, 'interesting', filters.interesting ? '1' : null)
  set(query, 'post', filters.post)
  const a = filters.area
  set(query, 'area', a ? [a.minLat, a.minLon, a.maxLat, a.maxLon].join(',') : null)
  return query
}

function set(query: Record<string, string>, key: string, value: string | null) {
  if (value) query[key] = value
  else delete query[key]
}

function parseJsonArray(raw: unknown): unknown[] {
  if (typeof raw !== 'string' || !raw) return []
  try {
    const parsed = JSON.parse(raw)
    if (Array.isArray(parsed)) return parsed
  } catch {
    // malformata: la ignoriamo
  }
  return []
}

function parsePostFilter(raw: unknown): PostFilter | null {
  return raw === 'IN_POST' || raw === 'PUBLISHED' || raw === 'NEVER_PUBLISHED' ? raw : null
}

/** "minLat,minLon,maxLat,maxLon" */
function parseArea(raw: unknown): GeoArea | null {
  if (typeof raw !== 'string') return null
  const parts = raw.split(',')
  if (parts.length !== 4 || parts.some((p) => p.trim() === '')) return null
  const [minLat, minLon, maxLat, maxLon] = parts.map(Number) as [number, number, number, number]
  if ([minLat, minLon, maxLat, maxLon].some((n) => !Number.isFinite(n))) return null
  if (minLat > maxLat || minLon > maxLon) return null
  return { minLat, maxLat, minLon, maxLon }
}

/** Posizione della mappa nella query string (`at`): "lat,lon,zoom", arrotondati (circa 1 m e due decimali di zoom). */
export function mapViewToQuery(view: MapView): string {
  const [lon, lat] = view.center
  const parts = [round(lat, 5), round(lon, 5), round(view.zoom, 2)]
  const bearing = round(normalizeBearing(view.bearing ?? 0), 0)
  // la rotazione solo se la mappa non punta a nord
  if (bearing !== 0) parts.push(bearing)
  return parts.join(',')
}

export function mapViewFromQuery(raw: unknown): MapView | null {
  if (typeof raw !== 'string') return null
  const parts = raw.split(',')
  if (parts.length < 3 || parts.length > 4 || parts.some((p) => p.trim() === '')) return null
  const numbers = parts.map(Number)
  if (numbers.some((n) => !Number.isFinite(n))) return null
  const [lat, lon, zoom, bearing] = numbers as [number, number, number, number | undefined]
  if (Math.abs(lat) > 90 || Math.abs(lon) > 180 || zoom < 0 || zoom > 22) return null
  const view: MapView = { center: [lon, lat], zoom }
  if (bearing !== undefined && normalizeBearing(bearing) !== 0)
    view.bearing = normalizeBearing(bearing)
  return view
}

/** Rotazione tra -180 (escluso) e 180 gradi. */
function normalizeBearing(bearing: number): number {
  const b = ((((bearing + 180) % 360) + 360) % 360) - 180
  return b === -180 ? 180 : b
}

/** Ci sono filtri o una posizione della mappa nella query string? */
export function hasMapQuery(query: LocationQuery | Record<string, string>): boolean {
  return ['sort', 'tags', 'kind', 'from', 'to', 'interesting', 'post', 'at'].some(
    (k) => query[k] !== undefined,
  )
}

function round(n: number, digits: number): number {
  const f = 10 ** digits
  return Math.round(n * f) / f
}
