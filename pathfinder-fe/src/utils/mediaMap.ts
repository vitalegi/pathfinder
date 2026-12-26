import type { Map as MapLibreMap, Marker } from 'maplibre-gl'
import type { GeoArea, MediaClusterDto } from '@/types/media'
import { COVER_MAX_MEDIA, coverUrl, visibleArea } from '@/utils/mapGeometry'
import { attachMarkerGestures } from '@/utils/markerGestures'
import type { MapView } from '@/stores/map'

/**
 * Mappa della sezione "Mappa" (issue #67), isolata qui come lo Swiper del viewer: MapLibre GL (BSD-3) con le tile
 * vettoriali di OpenFreeMap, che seguono il tema chiaro o scuro. Nei test si sostituisce con un finto.
 */
const STYLE_LIGHT = 'https://tiles.openfreemap.org/styles/liberty'
const STYLE_DARK = 'https://tiles.openfreemap.org/styles/dark'
/** Margine attorno all'area quando la mappa ci zooma sopra */
const FIT_PADDING_PX = 48
const FIT_MAX_ZOOM = 17

export interface MediaMapOptions {
  dark: boolean
  /** Posizione da ritrovare; null = mondo intero */
  view: MapView | null
  /** A ogni fine spostamento o zoom: area visibile e zoom */
  onMoveEnd: (area: GeoArea, zoom: number) => void
}

export interface MediaMapHandlers {
  onTap: (cluster: MediaClusterDto) => void
  onOpen: (cluster: MediaClusterDto) => void
}

export interface MediaMap {
  setClusters(clusters: MediaClusterDto[], handlers: MediaMapHandlers): void
  fitArea(area: GeoArea): void
  view(): MapView
  setDark(dark: boolean): void
  destroy(): void
}

export async function createMediaMap(el: HTMLElement, options: MediaMapOptions): Promise<MediaMap> {
  const maplibregl = await import('maplibre-gl')
  await import('maplibre-gl/dist/maplibre-gl.css')
  // Il worker di MapLibre si cerca accanto al suo modulo, che nel build di Vite non c'è: lo indichiamo noi
  // (file a parte, servito dal nostro dominio)
  const { default: workerUrl } = await import('maplibre-gl/dist/maplibre-gl-worker.mjs?url')
  maplibregl.setWorkerUrl(workerUrl)

  const map: MapLibreMap = new maplibregl.Map({
    container: el,
    style: options.dark ? STYLE_DARK : STYLE_LIGHT,
    center: options.view?.center ?? [12, 30],
    zoom: options.view?.zoom ?? 1,
    renderWorldCopies: false,
    dragRotate: false,
    pitchWithRotate: false,
    touchPitch: false,
    attributionControl: { compact: true },
  })
  map.touchZoomRotate.disableRotation()
  map.keyboard.disableRotation()

  // Nomi dei luoghi in italiano dove ci sono (es. "Monaco di Baviera"), altrimenti in caratteri latini o locali
  map.on('style.load', () => localizeLabels(map))

  const emitMove = () => {
    const b = map.getBounds()
    options.onMoveEnd(
      visibleArea({
        west: b.getWest(),
        south: b.getSouth(),
        east: b.getEast(),
        north: b.getNorth(),
      }),
      map.getZoom(),
    )
  }
  map.on('load', emitMove)
  map.on('moveend', emitMove)

  let markers: Marker[] = []

  return {
    setClusters(clusters, handlers) {
      for (const m of markers) m.remove()
      markers = clusters.map((cluster) => {
        const element = markerElement(cluster)
        attachMarkerGestures(element, {
          onTap: () => handlers.onTap(cluster),
          onOpen: () => handlers.onOpen(cluster),
        })
        return new maplibregl.Marker({ element })
          .setLngLat([cluster.longitude, cluster.latitude])
          .addTo(map)
      })
    },
    fitArea(area) {
      map.fitBounds(
        [
          [area.minLon, area.minLat],
          [area.maxLon, area.maxLat],
        ],
        { padding: FIT_PADDING_PX, maxZoom: FIT_MAX_ZOOM },
      )
    },
    view() {
      const c = map.getCenter()
      return { center: [c.lng, c.lat], zoom: map.getZoom() }
    },
    setDark(dark) {
      map.setStyle(dark ? STYLE_DARK : STYLE_LIGHT)
    },
    destroy() {
      map.remove()
    },
  }
}

function localizeLabels(map: MapLibreMap) {
  for (const layer of map.getStyle().layers ?? []) {
    if (layer.type !== 'symbol') continue
    const field = map.getLayoutProperty(layer.id, 'text-field')
    if (field && JSON.stringify(field).includes('name')) {
      map.setLayoutProperty(layer.id, 'text-field', [
        'coalesce',
        ['get', 'name:it'],
        ['get', 'name:latin'],
        ['get', 'name'],
      ])
    }
  }
}

/** Segnaposto: la copertina con il numero di media, oppure un cerchio con il numero (più grande se sono tanti). */
function markerElement(cluster: MediaClusterDto): HTMLElement {
  const el = document.createElement('button')
  el.type = 'button'
  el.className = 'media-map-marker'
  el.setAttribute('aria-label', `${cluster.count} media`)
  const url = cluster.count <= COVER_MAX_MEDIA ? coverUrl(cluster) : null
  const count = document.createElement('span')
  count.className = 'media-map-count'
  count.textContent = String(cluster.count)
  if (url) {
    el.classList.add('media-map-marker--cover')
    const img = document.createElement('img')
    img.src = url
    img.alt = ''
    img.draggable = false
    el.append(img, count)
  } else {
    const size = Math.round(32 + Math.min(Math.log10(cluster.count), 4) * 8)
    el.style.width = `${size}px`
    el.style.height = `${size}px`
    el.append(count)
  }
  return el
}
