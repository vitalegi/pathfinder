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
  /** Post per i social in cui compare, dal più recente */
  posts: MediaPostRefDto[]
}

/** Stato di un post per i social: Bozza → Da pubblicare → Pubblicato */
export type PostStatus = 'DRAFT' | 'READY' | 'PUBLISHED'

/** Filtro della ricerca sui post in cui compare un media */
export type PostFilter = 'IN_POST' | 'PUBLISHED' | 'NEVER_PUBLISHED'

export interface MediaPostRefDto {
  postId: string
  title: string
  status: PostStatus
  /** Data di pubblicazione ("AAAA-MM-GG"), prevista o effettiva */
  publishDate: string | null
}

/** Post nell'elenco: copertina (primo media) e numero di media fuori dal Cestino */
export interface SocialPostSummaryDto {
  postId: string
  title: string
  status: PostStatus
  publishDate: string | null
  mediaCount: number
  cover: MediaSummaryDto | null
}

export interface SocialPostDto {
  postId: string
  title: string
  caption: string
  publishDate: string | null
  status: PostStatus
  tags: MediaTagValueDto[]
  /** In ordine, senza i media nel Cestino */
  media: MediaSummaryDto[]
}

export interface UpdateSocialPostRequest {
  title: string
  caption: string
  publishDate: string | null
  status: PostStatus
  tags: MediaTagValueDto[]
  mediaIds: string[]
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
  post: PostFilter | null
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
    post: null,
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
/** Rettangolo di coordinate (gradi), estremi inclusi. */
export interface GeoArea {
  minLat: number
  maxLat: number
  minLon: number
  maxLon: number
}

/** Gruppo di media sulla mappa (POST /media/map). */
export interface MediaClusterDto extends GeoArea {
  /** Centro: media delle coordinate dei media del gruppo */
  latitude: number
  longitude: number
  count: number
  /** Il media più recente, solo per i gruppi piccoli (al massimo 50 media) */
  cover: MediaSummaryDto | null
}

export interface FilterPayload {
  tagFilters: TagFilterDto[]
  sortDir: 'asc' | 'desc'
  kind: Kind[]
  takenFrom: string | null
  takenTo: string | null
  interesting: boolean
  post: PostFilter | null
  /** Area scelta sulla mappa, null = nessuna */
  area: GeoArea | null
}
