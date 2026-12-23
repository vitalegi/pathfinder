/** Sezioni mostrate da GalleryView. */
export type GalleryMode = 'gallery' | 'onThisDay' | 'picOfTheDay' | 'trash' | 'lucky' | 'social'

interface NamedRoute {
  name: string
  params: { mediaId?: string }
}

// La galleria ha la griglia sulla home e il viewer su /gallery/:mediaId; le altre sezioni hanno una sola
// rotta con il media opzionale nel path
const ROUTES: Record<GalleryMode, { grid: string; viewer: string }> = {
  gallery: { grid: 'home', viewer: 'gallery-media' },
  onThisDay: { grid: 'on-this-day', viewer: 'on-this-day' },
  picOfTheDay: { grid: 'pic-of-the-day', viewer: 'pic-of-the-day' },
  trash: { grid: 'trash', viewer: 'trash' },
  social: { grid: 'social', viewer: 'social' },
  // "Mi sento fortunato" non ha una griglia: chiudendo il viewer si torna alla galleria
  lucky: { grid: 'home', viewer: 'lucky' },
}

/** Rotta della griglia di una sezione. */
export function gridRoute(mode: GalleryMode): NamedRoute {
  return { name: ROUTES[mode].grid, params: {} }
}

/** Rotta del viewer di un media di una sezione. */
export function viewerRoute(mode: GalleryMode, mediaId: string): NamedRoute {
  return { name: ROUTES[mode].viewer, params: { mediaId } }
}
