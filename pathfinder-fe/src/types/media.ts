export type Kind = 'IMAGE' | 'VIDEO'

export type MediaAssetType = 'THUMB_SMALL' | 'THUMB_LARGE' | 'PREVIEW' | 'ORIGINAL'

export interface MediaAssetDto {
  mediaId: string
  mediaAssetId: string
  mediaAssetType: MediaAssetType
  assetKind: Kind
  width: number | null
  height: number | null
  sizeBytes: number | null
  contentType: string | null
  storagePath: string
  url: string
}

/** Valore di un tag in forma compatta: namespace e name si ricavano dal tagId (store dei tag). */
export interface MediaTagValueDto {
  tagId: string
  value: string
}

export interface MediaSummaryDto {
  mediaId: string
  filename: string
  kind: Kind
  gpsLatitude: number | null
  gpsLongitude: number | null
  gpsAltitude: number | null
  takenAt: string | null
  width: number | null
  height: number | null
  sizeBytes: number | null
  durationMilliseconds: number | null
  contentType: string | null
  assets: MediaAssetDto[]
  tags: MediaTagValueDto[]
  /** Segnato come candidato per i social ("Interessante") */
  interesting: boolean
}

/** Media uscito come "Pic of the day" nel giorno dato (ISO, Europe/Rome). */
export interface PicOfTheDayDto {
  day: string
  media: MediaSummaryDto
}

export interface TagFilterDto {
  tagId: string
  values: string[]
}

export interface MediaSearchRequestDto {
  tagFilters: TagFilterDto[] | null
  kinds: Kind[] | null
  takenAfter: string | null
  takenBefore: string | null
  minWidth: number | null
  maxWidth: number | null
  minHeight: number | null
  maxHeight: number | null
  minLat: number | null
  maxLat: number | null
  minLon: number | null
  maxLon: number | null
  sortDir: 'asc' | 'desc'
  cursor: string | null
  pageSize: number | null
  /** 1-12, insieme a takenDay: media scattati in quel giorno di qualunque anno (Europe/Rome) */
  takenMonth: number | null
  takenDay: number | null
  /** true: solo i media segnati come "interessanti" per i social */
  interesting: boolean | null
}

/** Richiesta senza filtri: base da completare con i campi che servono. */
export function emptySearchRequest(): MediaSearchRequestDto {
  return {
    tagFilters: null,
    kinds: null,
    takenAfter: null,
    takenBefore: null,
    minWidth: null,
    maxWidth: null,
    minHeight: null,
    maxHeight: null,
    minLat: null,
    maxLat: null,
    minLon: null,
    maxLon: null,
    sortDir: 'desc',
    cursor: null,
    pageSize: null,
    takenMonth: null,
    takenDay: null,
    interesting: null,
  }
}

export interface PageResponse<T> {
  items: T[]
  cursor: string | null
}

/** Ritorna il primo asset disponibile tra i tipi passati, in ordine di preferenza. */
export function pickAsset(
  media: MediaSummaryDto,
  preferredTypes: MediaAssetType[],
): MediaAssetDto | undefined {
  for (const type of preferredTypes) {
    const found = media.assets.find((asset) => asset.mediaAssetType === type)
    if (found) return found
  }
  return media.assets[0]
}

/** Filtri scelti nel pannello della galleria; le date sono giorni di Roma "AAAA-MM-GG", null = nessun limite. */
export interface FilterPayload {
  tagFilters: TagFilterDto[]
  sortDir: 'asc' | 'desc'
  kind: Kind[]
  takenFrom: string | null
  takenTo: string | null
  interesting: boolean
}
