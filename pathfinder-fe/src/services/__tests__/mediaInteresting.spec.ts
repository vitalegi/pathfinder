import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import type { MediaSummaryDto } from '@/types/media'

const json = vi.fn<(path: string, init?: { method?: string; body?: unknown }) => Promise<unknown>>()
vi.mock('@/api', () => ({
  api: { json: (path: string, init?: { method?: string; body?: unknown }) => json(path, init) },
}))

const { setInteresting } = await import('../mediaInteresting')
const { useMediaStore } = await import('@/stores/media')
const { useOnThisDayStore } = await import('@/stores/onThisDay')
const { usePicOfTheDayStore } = await import('@/stores/picOfTheDay')
const { useLuckyStore } = await import('@/stores/lucky')
const { useSocialStore } = await import('@/stores/social')

function items(...ids: string[]): MediaSummaryDto[] {
  return ids.map((mediaId) => ({ mediaId, interesting: false }) as MediaSummaryDto)
}

function interesting(list: { items: MediaSummaryDto[] }): string[] {
  return list.items.filter((m) => m.interesting).map((m) => m.mediaId)
}

describe('mediaInteresting', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    json.mockReset()
    json.mockResolvedValue(undefined)
    useMediaStore().items = items('a', 'b')
    useOnThisDayStore().items = items('a')
    usePicOfTheDayStore().items = items('b', 'a')
    useLuckyStore().items = items('a')
  })

  describe('given media shown in several sections', () => {
    describe('when they are marked as interesting', () => {
      it('then the backend marks them and every section shows the mark', async () => {
        await setInteresting(['a'], true)

        expect(json).toHaveBeenCalledWith('/media/interesting/add', { method: 'POST', body: ['a'] })
        expect(interesting(useMediaStore())).toEqual(['a'])
        expect(interesting(useOnThisDayStore())).toEqual(['a'])
        expect(interesting(usePicOfTheDayStore())).toEqual(['a'])
        expect(interesting(useLuckyStore())).toEqual(['a'])
      })

      it('then the "Social" section is read again at the next opening', async () => {
        useSocialStore().loaded = true

        await setInteresting(['a'], true)

        expect(useSocialStore().loaded).toBe(false)
      })
    })
  })

  describe('given an interesting media in the "Social" section', () => {
    describe('when the mark is removed', () => {
      it('then it leaves the section and loses the mark elsewhere', async () => {
        useMediaStore().items = [{ mediaId: 'a', interesting: true } as MediaSummaryDto]
        useSocialStore().items = [
          { mediaId: 'a', interesting: true } as MediaSummaryDto,
          { mediaId: 'b', interesting: true } as MediaSummaryDto,
        ]

        await setInteresting(['a'], false)

        expect(json).toHaveBeenCalledWith('/media/interesting/remove', {
          method: 'POST',
          body: ['a'],
        })
        expect(useSocialStore().items.map((m) => m.mediaId)).toEqual(['b'])
        expect(interesting(useMediaStore())).toEqual([])
      })
    })
  })

  describe('given the backend refuses', () => {
    it('then the error reaches the caller and nothing changes', async () => {
      json.mockRejectedValue(new Error('403'))

      await expect(setInteresting(['a'], true)).rejects.toThrow('403')

      expect(interesting(useMediaStore())).toEqual([])
    })
  })
})
