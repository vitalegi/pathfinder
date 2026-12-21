import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import type { MediaSummaryDto, PageResponse } from '@/types/media'

const json = vi.fn<(path: string) => Promise<PageResponse<MediaSummaryDto>>>()
vi.mock('@/api', () => ({ api: { json: (path: string) => json(path) } }))

const { useTrashStore } = await import('../trash')

function page(ids: string[], cursor: string | null): PageResponse<MediaSummaryDto> {
  return { items: ids.map((mediaId) => ({ mediaId }) as MediaSummaryDto), cursor }
}

describe('trash store', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    json.mockReset()
  })

  describe('given an empty trash store', () => {
    describe('when it is loaded and scrolled', () => {
      it('then it reads the pages of the trash with the cursor', async () => {
        json.mockResolvedValueOnce(page(['a', 'b'], 'c1')).mockResolvedValueOnce(page(['c'], null))
        const store = useTrashStore()

        await store.load()
        await store.fetchNextPage()

        expect(json.mock.calls.map(([path]) => path)).toEqual([
          '/media/trash?pageSize=60',
          '/media/trash?pageSize=60&cursor=c1',
        ])
        expect(store.items.map((m) => m.mediaId)).toEqual(['a', 'b', 'c'])
        expect(store.hasMore).toBe(false)
      })
    })
  })

  describe('given a loaded trash', () => {
    describe('when it is loaded again', () => {
      it('then it starts over from the first page', async () => {
        json.mockResolvedValue(page(['a'], null))
        const store = useTrashStore()
        await store.load()

        await store.load()

        expect(json).toHaveBeenCalledTimes(2)
        expect(store.items.map((m) => m.mediaId)).toEqual(['a'])
      })
    })
  })

  describe('given the backend fails', () => {
    it('then the error is shown', async () => {
      json.mockRejectedValue(new Error('boom'))
      const store = useTrashStore()

      await store.load()

      expect(store.error).toBe('Impossibile caricare il Cestino')
      expect(store.items).toEqual([])
    })
  })
})
