import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import ui from '@nuxt/ui/vue-plugin'
import { createMemoryHistory, createRouter } from 'vue-router'
import type { GeoArea, MediaClusterDto } from '@/types/media'
import type { MediaMapOptions, MediaMapHandlers } from '@/utils/mediaMap'

const json = vi.fn<(path: string, init?: { body?: unknown }) => Promise<unknown>>()
vi.mock('@/api', () => ({
  api: { json: (path: string, init?: { body?: unknown }) => json(path, init) },
}))

// La mappa vera (MapLibre, WebGL) non gira in jsdom: un finto che registra le chiamate
const fakeMap = {
  options: null as MediaMapOptions | null,
  handlers: null as MediaMapHandlers | null,
  clusters: [] as MediaClusterDto[],
  fitArea: vi.fn<(area: GeoArea) => void>(),
  destroy: vi.fn<() => void>(),
}
vi.mock('@/utils/mediaMap', () => ({
  createMediaMap: async (_el: HTMLElement, options: MediaMapOptions) => {
    fakeMap.options = options
    return {
      setClusters: (clusters: MediaClusterDto[], handlers: MediaMapHandlers) => {
        fakeMap.clusters = clusters
        fakeMap.handlers = handlers
      },
      fitArea: fakeMap.fitArea,
      view: () => ({ center: [8, 45] as [number, number], zoom: 7 }),
      setDark: () => {},
      destroy: fakeMap.destroy,
    }
  },
}))

const { default: MapView } = await import('../MapView.vue')
const { useMediaStore } = await import('@/stores/media')
const { useMapStore } = await import('@/stores/map')

const Empty = { template: '<div />' }
const router = createRouter({
  history: createMemoryHistory(),
  routes: [
    { path: '/', name: 'home', component: Empty },
    { path: '/map', name: 'map', component: Empty },
  ],
})

const area = { minLat: 40, maxLat: 50, minLon: 5, maxLon: 15 }
const cluster = (count: number, over: Partial<MediaClusterDto> = {}): MediaClusterDto => ({
  latitude: 45,
  longitude: 8,
  count,
  minLat: 44.9,
  maxLat: 45.1,
  minLon: 7.9,
  maxLon: 8.1,
  cover: null,
  ...over,
})

async function mountView(clusters: MediaClusterDto[]) {
  json.mockResolvedValue(clusters)
  await router.push('/map')
  const wrapper = mount(MapView, {
    global: { plugins: [ui, router], stubs: { GalleryToolbar: true, FilterSheet: true } },
  })
  await flushPromises()
  fakeMap.options!.onMoveEnd(area, 6.4)
  await flushPromises()
  return wrapper
}

describe('MapView', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    json.mockReset()
    fakeMap.fitArea.mockReset()
    fakeMap.handlers = null
  })

  describe('given the map is moved', () => {
    it('then the groups of the visible area are loaded and shown', async () => {
      await mountView([cluster(3)])

      expect(json).toHaveBeenCalledWith('/media/map', expect.objectContaining({ method: 'POST' }))
      expect(json.mock.lastCall![1]!.body).toMatchObject({ ...area, zoom: 6 })
      expect(fakeMap.clusters.map((c) => c.count)).toEqual([3])
    })
  })

  describe('given the first groups', () => {
    it('then the map fits all of them, only once', async () => {
      await mountView([cluster(3), cluster(2, { minLat: 40, maxLat: 41, minLon: 12, maxLon: 13 })])
      fakeMap.options!.onMoveEnd(area, 7)
      await flushPromises()

      expect(fakeMap.fitArea).toHaveBeenCalledExactlyOnceWith({
        minLat: 40,
        maxLat: 45.1,
        minLon: 7.9,
        maxLon: 13,
      })
    })
  })

  describe('given a group with at most 50 media', () => {
    describe('when it is tapped', () => {
      it('then the gallery opens on its media, with the map filters', async () => {
        // given
        await mountView([cluster(50)])
        useMapStore().filters.kind = ['IMAGE']
        // when
        fakeMap.handlers!.onTap(cluster(50))
        await flushPromises()
        // then
        expect(router.currentRoute.value.name).toBe('home')
        expect(router.currentRoute.value.query.area).toBe('44.9,7.9,45.1,8.1')
        expect(router.currentRoute.value.query.kind).toBe('["IMAGE"]')
        expect(useMediaStore().filters.area).toEqual({
          minLat: 44.9,
          maxLat: 45.1,
          minLon: 7.9,
          maxLon: 8.1,
        })
      })
    })
  })

  describe('given a group with more than 50 media', () => {
    describe('when it is tapped', () => {
      it('then the gallery opens on its media too', async () => {
        await mountView([cluster(51)])
        fakeMap.fitArea.mockReset()

        fakeMap.handlers!.onTap(cluster(51))
        await flushPromises()

        expect(router.currentRoute.value.name).toBe('home')
        expect(router.currentRoute.value.query.area).toBe('44.9,7.9,45.1,8.1')
        expect(fakeMap.fitArea).not.toHaveBeenCalled()
      })
    })

    describe('when it is held or double clicked', () => {
      it('then the gallery opens on its media', async () => {
        await mountView([cluster(51)])

        fakeMap.handlers!.onOpen(cluster(51))
        await flushPromises()

        expect(router.currentRoute.value.name).toBe('home')
      })
    })

    describe('when all its media are in the same point', () => {
      it('then a tap opens the gallery, since zooming would not split it', async () => {
        const point = cluster(80, { minLat: 45, maxLat: 45, minLon: 8, maxLon: 8 })
        await mountView([point])

        fakeMap.handlers!.onTap(point)
        await flushPromises()

        expect(router.currentRoute.value.query.area).toBe('45,8,45,8')
      })
    })
  })

  describe('given the map is moved or the filters change', () => {
    it('then filters and position are in the query string', async () => {
      // given
      await mountView([])
      useMapStore().filters.kind = ['IMAGE']
      // when
      fakeMap.options!.onMoveEnd(area, 7)
      await flushPromises()
      // then
      expect(router.currentRoute.value.name).toBe('map')
      expect(router.currentRoute.value.query).toMatchObject({ kind: '["IMAGE"]', at: '45,8,7' })
    })
  })

  describe('given filters and a position in the query string', () => {
    it('then the map opens there, with those filters', async () => {
      // given
      json.mockResolvedValue([])
      await router.push('/map?kind=%5B%22VIDEO%22%5D&at=46,9,10')
      // when
      mount(MapView, {
        global: { plugins: [ui, router], stubs: { GalleryToolbar: true, FilterSheet: true } },
      })
      await flushPromises()
      fakeMap.options!.onMoveEnd(area, 10)
      await flushPromises()
      // then
      expect(fakeMap.options!.view).toEqual({ center: [9, 46], zoom: 10 })
      expect(json.mock.lastCall![1]!.body).toMatchObject({ kinds: ['VIDEO'] })
    })
  })

  describe('given a rotated position in the query string', () => {
    it('then the map opens rotated', async () => {
      // given
      json.mockResolvedValue([])
      await router.push('/map?at=46,9,10,45')
      // when
      mount(MapView, {
        global: { plugins: [ui, router], stubs: { GalleryToolbar: true, FilterSheet: true } },
      })
      await flushPromises()
      // then
      expect(fakeMap.options!.view).toEqual({ center: [9, 46], zoom: 10, bearing: 45 })
    })
  })

  describe('given the section is left', () => {
    it('then the position of the map is kept for the next opening', async () => {
      const wrapper = await mountView([])

      wrapper.unmount()

      expect(useMapStore().view).toEqual({ center: [8, 45], zoom: 7 })
      expect(fakeMap.destroy).toHaveBeenCalled()
    })
  })
})
