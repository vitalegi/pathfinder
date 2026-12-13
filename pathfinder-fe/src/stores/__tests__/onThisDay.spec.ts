import { beforeEach, describe, expect, it, vi } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'
import type { MediaSearchRequestDto, PageResponse, MediaSummaryDto } from '@/types/media'

const json =
  vi.fn<
    (
      path: string,
      options: { method: string; body: MediaSearchRequestDto },
    ) => Promise<PageResponse<MediaSummaryDto>>
  >()
vi.mock('@/api', () => ({ api: { json: (...args: Parameters<typeof json>) => json(...args) } }))

const { useOnThisDayStore } = await import('../onThisDay')

function page(ids: string[], cursor: string | null): PageResponse<MediaSummaryDto> {
  return {
    items: ids.map((mediaId) => ({ mediaId }) as MediaSummaryDto),
    cursor,
  }
}

describe('useOnThisDayStore', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    json.mockReset()
  })

  describe('given an empty store', () => {
    describe('when it is loaded for a day', () => {
      it('then it searches that day and month in every year, newest first', async () => {
        // given
        json.mockResolvedValue(page(['a', 'b'], 'next'))
        const store = useOnThisDayStore()
        // when
        await store.loadDay({ month: 12, day: 13 })
        // then
        expect(json).toHaveBeenCalledTimes(1)
        const [path, options] = json.mock.calls[0]!
        expect(path).toBe('/media/search')
        expect(options.body).toMatchObject({
          takenMonth: 12,
          takenDay: 13,
          sortDir: 'desc',
          cursor: null,
          tagFilters: null,
        })
        expect(store.items.map((m) => m.mediaId)).toEqual(['a', 'b'])
        expect(store.hasMore).toBe(true)
      })
    })
  })

  describe('given a store already loaded for the same day', () => {
    describe('when it is loaded again', () => {
      it('then it keeps the items without a new request', async () => {
        // given
        json.mockResolvedValue(page(['a'], null))
        const store = useOnThisDayStore()
        await store.loadDay({ month: 12, day: 13 })
        // when
        await store.loadDay({ month: 12, day: 13 })
        // then
        expect(json).toHaveBeenCalledTimes(1)
        expect(store.items.map((m) => m.mediaId)).toEqual(['a'])
      })
    })
  })

  describe('given a store loaded yesterday', () => {
    describe('when it is loaded for today', () => {
      it('then it drops the old items and searches the new day', async () => {
        // given
        json.mockResolvedValueOnce(page(['old'], null)).mockResolvedValueOnce(page(['new'], null))
        const store = useOnThisDayStore()
        await store.loadDay({ month: 12, day: 12 })
        // when
        await store.loadDay({ month: 12, day: 13 })
        // then
        expect(json.mock.calls[1]![1].body).toMatchObject({ takenMonth: 12, takenDay: 13 })
        expect(store.items.map((m) => m.mediaId)).toEqual(['new'])
      })
    })
  })

  describe('given a first page with a cursor', () => {
    describe('when the next page is fetched', () => {
      it('then it sends the cursor and appends the items', async () => {
        // given
        json.mockResolvedValueOnce(page(['a'], 'c1')).mockResolvedValueOnce(page(['b'], null))
        const store = useOnThisDayStore()
        await store.loadDay({ month: 12, day: 13 })
        // when
        await store.fetchNextPage()
        // then
        expect(json.mock.calls[1]![1].body).toMatchObject({
          cursor: 'c1',
          takenMonth: 12,
          takenDay: 13,
        })
        expect(store.items.map((m) => m.mediaId)).toEqual(['a', 'b'])
        expect(store.hasMore).toBe(false)
      })
    })
  })
})
