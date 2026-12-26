import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import type { MediaSearchRequestDto } from '@/types/media'

const json = vi.fn<(path: string, init?: { body?: unknown }) => Promise<unknown>>()
vi.mock('@/api', () => ({
  api: { json: (path: string, init?: { body?: unknown }) => json(path, init) },
}))

const { useMediaStore } = await import('../media')

function sentRequest(): MediaSearchRequestDto {
  return json.mock.calls[0]![1]!.body as MediaSearchRequestDto
}

describe('media store', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    json.mockReset()
    json.mockResolvedValue({ items: [], cursor: null })
  })

  describe('given a date range', () => {
    describe('when the gallery is searched', () => {
      it('then the whole days, in Rome, are sent as the taken range', async () => {
        await useMediaStore().setFilters({ takenFrom: '2026-01-15', takenTo: '2026-07-15' })

        expect(sentRequest().takenAfter).toBe('2026-01-14T23:00:00.000Z')
        expect(sentRequest().takenBefore).toBe('2026-07-15T21:59:59.999Z')
      })
    })
  })

  describe('given an area chosen on the map', () => {
    it('then the search asks only for the media taken inside it', async () => {
      await useMediaStore().setFilters({ area: { minLat: 45, maxLat: 46, minLon: 7, maxLon: 8.5 } })

      expect(sentRequest()).toMatchObject({ minLat: 45, maxLat: 46, minLon: 7, maxLon: 8.5 })
    })
  })

  describe('given only the start date', () => {
    it('then the search has no upper bound', async () => {
      await useMediaStore().setFilters({ takenFrom: '2026-01-15' })

      expect(sentRequest().takenAfter).toBe('2026-01-14T23:00:00.000Z')
      expect(sentRequest().takenBefore).toBeNull()
    })
  })

  describe('given the "only interesting" filter', () => {
    it('then the search asks only for the media marked for the social', async () => {
      await useMediaStore().setFilters({ interesting: true })

      expect(sentRequest().interesting).toBe(true)
    })
  })

  describe('given the "published" post filter', () => {
    it('then the search asks only for the media of a published post', async () => {
      await useMediaStore().setFilters({ post: 'PUBLISHED' })

      expect(sentRequest().post).toBe('PUBLISHED')
    })
  })

  describe('given no dates', () => {
    it('then the search is not limited by date', async () => {
      await useMediaStore().setFilters({})

      expect(sentRequest().takenAfter).toBeNull()
      expect(sentRequest().takenBefore).toBeNull()
      expect(sentRequest().interesting).toBeNull()
      expect(sentRequest().post).toBeNull()
    })
  })
})
