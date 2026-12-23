import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import type { MediaSummaryDto } from '@/types/media'

const json = vi.fn<(path: string, init?: { method?: string; body?: unknown }) => Promise<unknown>>()
vi.mock('@/api', () => ({
  api: { json: (path: string, init?: { method?: string; body?: unknown }) => json(path, init) },
}))

const { deleteMedia, purgeMedia, restoreMedia } = await import('../mediaTrash')
const { useMediaStore } = await import('@/stores/media')
const { useOnThisDayStore } = await import('@/stores/onThisDay')
const { usePicOfTheDayStore } = await import('@/stores/picOfTheDay')
const { useLuckyStore } = await import('@/stores/lucky')
const { useSocialStore } = await import('@/stores/social')
const { useTrashStore } = await import('@/stores/trash')

function items(...ids: string[]): MediaSummaryDto[] {
  return ids.map((mediaId) => ({ mediaId }) as MediaSummaryDto)
}

function ids(list: { items: MediaSummaryDto[] }): string[] {
  return list.items.map((m) => m.mediaId)
}

describe('mediaTrash', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    json.mockReset()
    json.mockResolvedValue(undefined)
  })

  describe('given a media shown in every section', () => {
    beforeEach(() => {
      useMediaStore().items = items('a', 'b')
      useOnThisDayStore().items = items('a', 'c')
      usePicOfTheDayStore().items = items('b', 'a')
      useLuckyStore().items = items('a', 'b')
      useSocialStore().items = items('b', 'a')
      useTrashStore().items = items('z')
      useTrashStore().loaded = true
    })

    describe('when it is deleted', () => {
      it('then it goes to the trash and disappears from every section', async () => {
        await deleteMedia(['a'])

        expect(json).toHaveBeenCalledWith('/media/delete', { method: 'POST', body: ['a'] })
        expect(ids(useMediaStore())).toEqual(['b'])
        expect(ids(useOnThisDayStore())).toEqual(['c'])
        expect(ids(usePicOfTheDayStore())).toEqual(['b'])
        expect(ids(useLuckyStore())).toEqual(['b'])
        expect(ids(useSocialStore())).toEqual(['b'])
        expect(useTrashStore().loaded).toBe(false)
      })
    })

    describe('when the backend refuses the deletion', () => {
      it('then the sections are left as they were', async () => {
        json.mockRejectedValueOnce(new Error('403'))

        await expect(deleteMedia(['a'])).rejects.toThrow('403')

        expect(ids(useMediaStore())).toEqual(['a', 'b'])
      })
    })
  })

  describe('given media in the trash', () => {
    beforeEach(() => {
      useTrashStore().items = items('x', 'y')
      useMediaStore().items = items('a')
      useOnThisDayStore().day = { month: 12, day: 21 }
      usePicOfTheDayStore().day = '2026-12-21'
      useSocialStore().loaded = true
    })

    describe('when one is restored', () => {
      it('then it leaves the trash and the sections reload to show it again', async () => {
        await restoreMedia(['x'])

        expect(json).toHaveBeenCalledWith('/media/restore', { method: 'POST', body: ['x'] })
        expect(ids(useTrashStore())).toEqual(['y'])
        expect(useMediaStore().items).toEqual([])
        expect(useOnThisDayStore().day).toBeNull()
        expect(usePicOfTheDayStore().day).toBeNull()
        expect(useSocialStore().loaded).toBe(false)
      })
    })

    describe('when one is deleted forever', () => {
      it('then it is purged and leaves the trash', async () => {
        await purgeMedia(['y'])

        expect(json).toHaveBeenCalledWith('/media/purge', { method: 'POST', body: ['y'] })
        expect(ids(useTrashStore())).toEqual(['x'])
      })
    })
  })
})
