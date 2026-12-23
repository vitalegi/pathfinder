import { beforeEach, describe, expect, it, vi } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'
import type { MediaSummaryDto } from '@/types/media'
import type { PicOfTheDayDto } from '@/types/media'

const json = vi.fn<(path: string) => Promise<PicOfTheDayDto[]>>()
vi.mock('@/api', () => ({ api: { json: (path: string) => json(path) } }))

const { usePicOfTheDayStore } = await import('../picOfTheDay')

function history(...entries: [string, string][]): PicOfTheDayDto[] {
  return entries.map(([day, mediaId]) => ({ day, media: { mediaId } as MediaSummaryDto }))
}

describe('usePicOfTheDayStore', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    json.mockReset()
  })

  describe('given an empty store', () => {
    describe('when it is loaded for a day', () => {
      it('then it fetches one media per day, from the most recent, with its day', async () => {
        // given
        json.mockResolvedValue(history(['2026-12-13', 'b'], ['2026-12-12', 'a']))
        const store = usePicOfTheDayStore()
        // when
        await store.loadDay('2026-12-13')
        // then
        expect(json).toHaveBeenCalledWith('/media/pic-of-the-day')
        expect(store.items.map((m) => m.mediaId)).toEqual(['b', 'a'])
        expect(store.dayByMediaId).toEqual({ b: '2026-12-13', a: '2026-12-12' })
        expect(store.byId('a')?.mediaId).toBe('a')
        expect(store.hasMore).toBe(false)
        expect(store.loading).toBe(false)
      })
    })
  })

  describe('given the same media on two days', () => {
    it('then it is shown once, on the most recent day', async () => {
      // given
      json.mockResolvedValue(history(['2026-12-13', 'a'], ['2026-12-12', 'b'], ['2026-12-11', 'a']))
      const store = usePicOfTheDayStore()
      // when
      await store.loadDay('2026-12-13')
      // then
      expect(store.items.map((m) => m.mediaId)).toEqual(['a', 'b'])
      expect(store.dayByMediaId.a).toBe('2026-12-13')
    })
  })

  describe('given a store already loaded for the same day', () => {
    describe('when it is loaded again', () => {
      it('then it keeps the items without a new request', async () => {
        // given
        json.mockResolvedValue(history(['2026-12-13', 'a']))
        const store = usePicOfTheDayStore()
        await store.loadDay('2026-12-13')
        // when
        await store.loadDay('2026-12-13')
        // then
        expect(json).toHaveBeenCalledTimes(1)
      })
    })

    describe('when it is loaded for the next day', () => {
      it('then it reloads the history', async () => {
        // given
        json
          .mockResolvedValueOnce(history(['2026-12-13', 'a']))
          .mockResolvedValueOnce(history(['2026-12-14', 'c'], ['2026-12-13', 'a']))
        const store = usePicOfTheDayStore()
        await store.loadDay('2026-12-13')
        // when
        await store.loadDay('2026-12-14')
        // then
        expect(json).toHaveBeenCalledTimes(2)
        expect(store.items.map((m) => m.mediaId)).toEqual(['c', 'a'])
      })
    })
  })

  describe('given the request fails', () => {
    describe('when it is loaded and then loaded again for the same day', () => {
      it('then it reports the error and retries the second time', async () => {
        // given
        json
          .mockRejectedValueOnce(new Error('boom'))
          .mockResolvedValueOnce(history(['2026-12-13', 'a']))
        const store = usePicOfTheDayStore()
        // when
        await store.loadDay('2026-12-13')
        const errorAfterFailure = store.error
        await store.loadDay('2026-12-13')
        // then
        expect(errorAfterFailure).toBe('Impossibile caricare il media del giorno')
        expect(store.error).toBeNull()
        expect(store.items.map((m) => m.mediaId)).toEqual(['a'])
      })
    })
  })
})
