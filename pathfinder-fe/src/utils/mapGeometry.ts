import type { GeoArea, MediaClusterDto } from '@/types/media'

/** I gruppi con al massimo tanti media mostrano la copertina e si aprono in galleria con un tap (come il backend) */
export const COVER_MAX_MEDIA = 50

/** Le mappe web (Mercatore) arrivano a circa 85 gradi di latitudine. */
const MAX_LAT = 85

export interface MapBounds {
  west: number
  south: number
  east: number
  north: number
}

/** Area visibile della mappa, limitata al mondo (zoomando indietro i bordi vanno oltre). */
export function visibleArea(bounds: MapBounds): GeoArea {
  return {
    minLat: clamp(bounds.south, -MAX_LAT, MAX_LAT),
    maxLat: clamp(bounds.north, -MAX_LAT, MAX_LAT),
    minLon: clamp(bounds.west, -180, 180),
    maxLon: clamp(bounds.east, -180, 180),
  }
}

/** Rettangolo che contiene tutti i media del gruppo: aprirlo in galleria mostra esattamente quei media. */
export function clusterArea(cluster: MediaClusterDto): GeoArea {
  return {
    minLat: cluster.minLat,
    maxLat: cluster.maxLat,
    minLon: cluster.minLon,
    maxLon: cluster.maxLon,
  }
}

/** Rettangolo che contiene tutti i gruppi, null senza gruppi. */
export function unionArea(clusters: MediaClusterDto[]): GeoArea | null {
  if (clusters.length === 0) return null
  return {
    minLat: Math.min(...clusters.map((c) => c.minLat)),
    maxLat: Math.max(...clusters.map((c) => c.maxLat)),
    minLon: Math.min(...clusters.map((c) => c.minLon)),
    maxLon: Math.max(...clusters.map((c) => c.maxLon)),
  }
}

/** Miniatura della copertina del gruppo, null senza copertina. */
export function coverUrl(cluster: MediaClusterDto): string | null {
  return cluster.cover?.assets.find((a) => a.mediaAssetType === 'THUMB_SMALL')?.url ?? null
}

function clamp(value: number, min: number, max: number) {
  return Math.min(Math.max(value, min), max)
}
