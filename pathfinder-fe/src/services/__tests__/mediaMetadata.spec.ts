import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import type { MediaSummaryDto } from '@/types/media'

const json = vi.fn<(path: string, init?: { method?: string; body?: unknown }) => Promise<unknown>>()
vi.mock('@/api', () => ({
  api: { json: (path: string, init?: { method?: string; body?: unknown }) => json(path, init) },
}))

const { updateMediaMetadata } = await import('../mediaMetadata')
const { useMediaStore } = await import('@/stores/media')
const { useOnThisDayStore } = await import('@/stores/onThisDay')
const { usePicOfTheDayStore } = await import('@/stores/picOfTheDay')
const { useLuckyStore } = await import('@/stores/lucky')
const { useSocialStore } = await import('@/stores/social')
const { useTagsStore } = await import('@/stores/tags')

function media(mediaId: string, filename = 'old.jpg'): MediaSummaryDto {
  return { mediaId, filename } as MediaSummaryDto
}

const request = { takenAt: '2024-07-14T10:05:00.000Z', gps: null, tags: [] }

describe('mediaMetadata', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    json.mockReset()
    useMediaStore().items = [media('a'), media('b')]
    useOnThisDayStore().items = [media('a')]
    usePicOfTheDayStore().items = [media('c'), media('a')]
    useLuckyStore().items = [media('a')]
    useSocialStore().items = [media('a')]
  })

  describe('given a media shown in several sections', () => {
    describe('when its metadata are saved', () => {
      it('then the backend gets the request and every section shows the updated media', async () => {
        json.mockImplementation(async (path) => (path === '/tags' ? [] : media('a', 'updated.jpg')))

        const updated = await updateMediaMetadata('a', request)

        expect(json).toHaveBeenCalledWith('/media/a/metadata', { method: 'PUT', body: request })
        expect(updated.filename).toBe('updated.jpg')
        expect(useMediaStore().items.map((m) => m.filename)).toEqual(['updated.jpg', 'old.jpg'])
        expect(useOnThisDayStore().items[0]!.filename).toBe('updated.jpg')
        expect(usePicOfTheDayStore().items.map((m) => m.filename)).toEqual([
          'old.jpg',
          'updated.jpg',
        ])
        expect(useLuckyStore().items[0]!.filename).toBe('updated.jpg')
        expect(useSocialStore().items[0]!.filename).toBe('updated.jpg')
      })

      it('then the tags are reloaded, so new tags and values can be resolved', async () => {
        useTagsStore().loaded = true
        json.mockImplementation(async (path) => (path === '/tags' ? [] : media('a')))

        await updateMediaMetadata('a', request)

        expect(json).toHaveBeenCalledWith('/tags', undefined)
      })
    })

    describe('when the backend refuses the change', () => {
      it('then the sections are left as they were', async () => {
        json.mockRejectedValueOnce(new Error('400'))

        await expect(updateMediaMetadata('a', request)).rejects.toThrow('400')

        expect(useMediaStore().items[0]!.filename).toBe('old.jpg')
      })
    })
  })
})
