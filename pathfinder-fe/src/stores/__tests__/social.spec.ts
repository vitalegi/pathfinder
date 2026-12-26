import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import type { MediaSearchRequestDto, MediaSummaryDto } from '@/types/media'

const json = vi.fn<(path: string, init?: { body?: unknown }) => Promise<unknown>>()
vi.mock('@/api', () => ({
  api: { json: (path: string, init?: { body?: unknown }) => json(path, init) },
}))

const { useSocialStore } = await import('../social')

const media = (...ids: string[]) => ids.map((mediaId) => ({ mediaId }) as MediaSummaryDto)

describe('useSocialStore', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    json.mockReset()
  })

  describe('given the "Interessanti" tab', () => {
    describe('when it is loaded', () => {
      it('then it searches only the interesting media, most recent first', async () => {
        // given
        json.mockResolvedValue({ items: media('a', 'b'), cursor: 'next' })
        const store = useSocialStore()
        // when
        await store.load()
        // then
        const [path, init] = json.mock.calls[0]!
        const request = init!.body as MediaSearchRequestDto
        expect(path).toBe('/media/search')
        expect(request.interesting).toBe(true)
        expect(request.sortDir).toBe('desc')
        expect(store.items.map((m) => m.mediaId)).toEqual(['a', 'b'])
        expect(store.hasMore).toBe(true)
        expect(store.loaded).toBe(true)
        expect(store.started).toBe(true)
      })
    })

    describe('when the next page is fetched', () => {
      it('then it continues from the cursor', async () => {
        // given
        json
          .mockResolvedValueOnce({ items: media('a'), cursor: 'next' })
          .mockResolvedValueOnce({ items: media('b'), cursor: null })
        const store = useSocialStore()
        await store.load()
        // when
        await store.fetchNextPage()
        // then
        expect((json.mock.calls[1]![1]!.body as MediaSearchRequestDto).cursor).toBe('next')
        expect(store.items.map((m) => m.mediaId)).toEqual(['a', 'b'])
        expect(store.hasMore).toBe(false)
      })
    })

    describe('when it is loaded again', () => {
      it('then it starts over from the first page', async () => {
        // given
        json
          .mockResolvedValueOnce({ items: media('a'), cursor: 'next' })
          .mockResolvedValueOnce({ items: media('c'), cursor: null })
        const store = useSocialStore()
        await store.load()
        // when
        await store.load()
        // then
        expect((json.mock.calls[1]![1]!.body as MediaSearchRequestDto).cursor).toBeNull()
        expect(store.items.map((m) => m.mediaId)).toEqual(['c'])
      })
    })
  })

  describe('given filters chosen in the "Interessanti" tab', () => {
    describe('when they are applied', () => {
      it('then it searches the interesting media with those filters, from the first page', async () => {
        // given
        json
          .mockResolvedValueOnce({ items: media('a'), cursor: 'next' })
          .mockResolvedValueOnce({ items: media('b'), cursor: null })
        const store = useSocialStore()
        await store.load()
        // when
        await store.setFilters({
          tagFilters: [{ tagId: 't1', values: ['Mare'] }],
          kind: ['VIDEO'],
          sortDir: 'asc',
          takenFrom: '2026-07-01',
          takenTo: '2026-07-31',
          post: 'NEVER_PUBLISHED',
        })
        // then
        const request = json.mock.calls[1]![1]!.body as MediaSearchRequestDto
        expect(request).toMatchObject({
          interesting: true,
          tagFilters: [{ tagId: 't1', values: ['Mare'] }],
          kinds: ['VIDEO'],
          sortDir: 'asc',
          takenAfter: '2026-06-30T22:00:00.000Z',
          takenBefore: '2026-07-31T21:59:59.999Z',
          post: 'NEVER_PUBLISHED',
          cursor: null,
        })
        expect(store.items.map((m) => m.mediaId)).toEqual(['b'])
      })
    })

    describe('when the tab is loaded again', () => {
      it('then the filters are kept', async () => {
        // given
        json.mockResolvedValue({ items: [], cursor: null })
        const store = useSocialStore()
        await store.setFilters({ kind: ['IMAGE'], post: 'IN_POST' })
        // when
        await store.load()
        // then
        const request = json.mock.calls[1]![1]!.body as MediaSearchRequestDto
        expect(request).toMatchObject({ interesting: true, kinds: ['IMAGE'], post: 'IN_POST' })
      })
    })
  })

  describe('given the request fails', () => {
    it('then it reports the error', async () => {
      json.mockRejectedValue(new Error('boom'))
      const store = useSocialStore()

      await store.load()

      expect(store.error).toBe('Impossibile caricare i media interessanti')
      expect(store.hasMore).toBe(false)
    })
  })
})
