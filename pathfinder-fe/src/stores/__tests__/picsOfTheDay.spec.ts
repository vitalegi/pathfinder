import { beforeEach, describe, expect, it, vi } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'
import type { MediaSummaryDto } from '@/types/media'

const json = vi.fn<(path: string) => Promise<MediaSummaryDto[]>>()
vi.mock('@/api', () => ({ api: { json: (path: string) => json(path) } }))

const { usePicsOfTheDayStore } = await import('../picsOfTheDay')

function media(...ids: string[]): MediaSummaryDto[] {
  return ids.map((mediaId) => ({ mediaId }) as MediaSummaryDto)
}

describe('usePicsOfTheDayStore', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    json.mockReset()
  })

  describe('given an empty store', () => {
    describe('when it is loaded for a day', () => {
      it('then it fetches the media of the day, in the order chosen by the backend, with no more pages', async () => {
        // given
        json.mockResolvedValue(media('b', 'a'))
        const store = usePicsOfTheDayStore()
        // when
        await store.loadDay('2026-12-13')
        // then
        expect(json).toHaveBeenCalledWith('/media/pics-of-the-day')
        expect(store.items.map((m) => m.mediaId)).toEqual(['b', 'a'])
        expect(store.byId('a')?.mediaId).toBe('a')
        expect(store.hasMore).toBe(false)
        expect(store.loading).toBe(false)
      })
    })
  })

  describe('given a store already loaded for the same day', () => {
    describe('when it is loaded again', () => {
      it('then it keeps the items without a new request', async () => {
        // given
        json.mockResolvedValue(media('a'))
        const store = usePicsOfTheDayStore()
        await store.loadDay('2026-12-13')
        // when
        await store.loadDay('2026-12-13')
        // then
        expect(json).toHaveBeenCalledTimes(1)
      })
    })

    describe('when it is loaded for the next day', () => {
      it('then it replaces the items with the new ones', async () => {
        // given
        json.mockResolvedValueOnce(media('a')).mockResolvedValueOnce(media('c', 'd'))
        const store = usePicsOfTheDayStore()
        await store.loadDay('2026-12-13')
        // when
        await store.loadDay('2026-12-14')
        // then
        expect(json).toHaveBeenCalledTimes(2)
        expect(store.items.map((m) => m.mediaId)).toEqual(['c', 'd'])
      })
    })
  })

  describe('given the request fails', () => {
    describe('when it is loaded and then loaded again for the same day', () => {
      it('then it reports the error and retries the second time', async () => {
        // given
        json.mockRejectedValueOnce(new Error('boom')).mockResolvedValueOnce(media('a'))
        const store = usePicsOfTheDayStore()
        // when
        await store.loadDay('2026-12-13')
        const errorAfterFailure = store.error
        await store.loadDay('2026-12-13')
        // then
        expect(errorAfterFailure).toBe('Impossibile caricare i media del giorno')
        expect(store.error).toBeNull()
        expect(store.items.map((m) => m.mediaId)).toEqual(['a'])
      })
    })
  })
})
