import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import type { MediaClusterDto } from '@/types/media'

const json = vi.fn<(path: string, init?: { body?: unknown }) => Promise<unknown>>()
vi.mock('@/api', () => ({
  api: { json: (path: string, init?: { body?: unknown }) => json(path, init) },
}))

const { useMapStore } = await import('../map')
const { useMediaStore } = await import('../media')

const area = { minLat: 40, maxLat: 50, minLon: 5, maxLon: 15 }
const cluster = (count: number) => ({ latitude: 45, longitude: 8, count }) as MediaClusterDto

describe('useMapStore', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    json.mockReset()
  })

  describe('given the gallery filters', () => {
    describe('when the map is opened the first time', () => {
      it('then it takes the gallery filters, without the area', () => {
        // given
        const gallery = useMediaStore()
        gallery.filters = { ...gallery.filters, kind: ['VIDEO'], area: { ...area } }
        const store = useMapStore()
        // when
        store.start()
        // then
        expect(store.filters.kind).toEqual(['VIDEO'])
        expect(store.filters.area).toBeNull()
      })
    })
  })

  describe('given a visible area and a zoom', () => {
    describe('when the groups are loaded', () => {
      it('then it asks for the groups of the area with the filters', async () => {
        // given
        json.mockResolvedValue([cluster(3)])
        const store = useMapStore()
        await store.setFilters({ ...store.filters, takenFrom: '2026-07-01', post: 'PUBLISHED' })
        // when
        await store.loadClusters(area, 8.6)
        // then
        const [path, init] = json.mock.lastCall!
        expect(path).toBe('/media/map')
        expect(init!.body).toMatchObject({
          ...area,
          zoom: 8,
          takenAfter: '2026-06-30T22:00:00.000Z',
          post: 'PUBLISHED',
        })
        expect(store.clusters.map((c) => c.count)).toEqual([3])
      })
    })

    describe('when an older answer arrives after a newer one', () => {
      it('then the older one is ignored', async () => {
        // given
        let answerOld: (value: unknown) => void = () => {}
        json
          .mockReturnValueOnce(new Promise((resolve) => (answerOld = resolve)))
          .mockResolvedValueOnce([cluster(2)])
        const store = useMapStore()
        // when
        const old = store.loadClusters(area, 5)
        await store.loadClusters(area, 9)
        answerOld([cluster(99)])
        await old
        // then
        expect(store.clusters.map((c) => c.count)).toEqual([2])
      })
    })

    describe('when the request fails', () => {
      it('then it reports the error', async () => {
        json.mockRejectedValue(new Error('boom'))
        const store = useMapStore()

        await store.loadClusters(area, 5)

        expect(store.error).toBe('Impossibile caricare la mappa')
      })
    })
  })

  describe('given new filters', () => {
    describe('when they are applied', () => {
      it('then the groups of the last area are loaded again with them', async () => {
        // given
        json.mockResolvedValue([])
        const store = useMapStore()
        await store.loadClusters(area, 6)
        // when
        await store.setFilters({ ...store.filters, kind: ['IMAGE'] })
        // then
        expect(json.mock.lastCall![1]!.body).toMatchObject({ ...area, zoom: 6, kinds: ['IMAGE'] })
      })
    })
  })
})
