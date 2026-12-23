import { beforeEach, describe, expect, it, vi } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'
import type { MediaSummaryDto } from '@/types/media'

const json = vi.fn<(path: string) => Promise<MediaSummaryDto | undefined>>()
vi.mock('@/api', () => ({ api: { json: (path: string) => json(path) } }))

const { useLuckyStore, MAX_ATTEMPTS } = await import('../lucky')

const media = (mediaId: string) => ({ mediaId }) as MediaSummaryDto

describe('useLuckyStore', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    json.mockReset()
  })

  describe('given no media in the link', () => {
    describe('when it starts', () => {
      it('then it shows a random media and already has the next one ready for the swipe', async () => {
        // given
        json.mockResolvedValueOnce(media('a')).mockResolvedValueOnce(media('b'))
        const store = useLuckyStore()
        // when
        const first = await store.start()
        // then
        expect(first).toBe('a')
        expect(json.mock.calls.map(([path]) => path)).toEqual(['/media/random', '/media/random'])
        expect(store.items.map((m) => m.mediaId)).toEqual(['a', 'b'])
        expect(store.hasMore).toBe(true)
        expect(store.loading).toBe(false)
      })
    })
  })

  describe('given the media of a link', () => {
    describe('when it starts', () => {
      it('then it shows that media first', async () => {
        // given
        json.mockResolvedValueOnce(media('m42')).mockResolvedValueOnce(media('b'))
        const store = useLuckyStore()
        // when
        const first = await store.start('m42')
        // then
        expect(first).toBe('m42')
        expect(json).toHaveBeenNthCalledWith(1, '/media/m42')
        expect(store.items.map((m) => m.mediaId)).toEqual(['m42', 'b'])
      })
    })

    describe('when that media no longer exists', () => {
      it('then it shows a random one instead', async () => {
        // given
        json
          .mockRejectedValueOnce(new Error('404'))
          .mockResolvedValueOnce(media('a'))
          .mockResolvedValueOnce(media('b'))
        const store = useLuckyStore()
        // when
        const first = await store.start('gone')
        // then
        expect(first).toBe('a')
        expect(store.items.map((m) => m.mediaId)).toEqual(['a', 'b'])
        expect(store.error).toBeNull()
      })
    })
  })

  describe('given a started visit', () => {
    describe('when the next page is fetched', () => {
      it('then a new random media is added after the ones already seen', async () => {
        // given
        json
          .mockResolvedValueOnce(media('a'))
          .mockResolvedValueOnce(media('b'))
          .mockResolvedValueOnce(media('c'))
        const store = useLuckyStore()
        await store.start()
        // when
        await store.fetchNextPage()
        // then
        expect(store.items.map((m) => m.mediaId)).toEqual(['a', 'b', 'c'])
      })
    })

    describe('when the random media was already seen', () => {
      it('then it asks for another one', async () => {
        // given
        json
          .mockResolvedValueOnce(media('a'))
          .mockResolvedValueOnce(media('b'))
          .mockResolvedValueOnce(media('a'))
          .mockResolvedValueOnce(media('c'))
        const store = useLuckyStore()
        await store.start()
        // when
        await store.fetchNextPage()
        // then
        expect(store.items.map((m) => m.mediaId)).toEqual(['a', 'b', 'c'])
      })
    })

    describe('when every attempt returns a media already seen', () => {
      it('then there are no more media to show', async () => {
        // given
        json.mockResolvedValueOnce(media('a')).mockResolvedValue(media('a'))
        const store = useLuckyStore()
        // when
        await store.start()
        // then
        expect(json).toHaveBeenCalledTimes(1 + MAX_ATTEMPTS)
        expect(store.items.map((m) => m.mediaId)).toEqual(['a'])
        expect(store.hasMore).toBe(false)
      })
    })

    describe('when it starts again', () => {
      it('then the media seen before are forgotten', async () => {
        // given
        json
          .mockResolvedValueOnce(media('a'))
          .mockResolvedValueOnce(media('b'))
          .mockResolvedValueOnce(media('c'))
          .mockResolvedValueOnce(media('d'))
        const store = useLuckyStore()
        await store.start()
        // when
        await store.start()
        // then
        expect(store.items.map((m) => m.mediaId)).toEqual(['c', 'd'])
      })
    })
  })

  describe('given an empty library', () => {
    it('then it starts with no media and nothing more to load', async () => {
      // given
      json.mockResolvedValue(undefined)
      const store = useLuckyStore()
      // when
      const first = await store.start()
      // then
      expect(first).toBeNull()
      expect(store.items).toEqual([])
      expect(store.hasMore).toBe(false)
    })
  })

  describe('given the request fails', () => {
    it('then it reports the error', async () => {
      // given
      json.mockRejectedValue(new Error('boom'))
      const store = useLuckyStore()
      // when
      const first = await store.start()
      // then
      expect(first).toBeNull()
      expect(store.error).toBe('Impossibile caricare un media a caso')
    })
  })
})
