import { beforeEach, describe, expect, it, vi } from 'vitest'
import type { MediaSummaryDto } from '@/types/media'

const json = vi.fn<(path: string) => Promise<MediaSummaryDto | undefined>>()
vi.mock('@/api', () => ({ api: { json: (path: string) => json(path) } }))

const { fetchPicOfTheDay } = await import('../picOfTheDay')

describe('fetchPicOfTheDay', () => {
  beforeEach(() => json.mockReset())

  describe('given the backend returns the media of the day', () => {
    describe('when it is fetched', () => {
      it('then it calls the endpoint and returns the media', async () => {
        // given
        const media = { mediaId: 'm1' } as MediaSummaryDto
        json.mockResolvedValue(media)
        // when
        const result = await fetchPicOfTheDay()
        // then
        expect(json).toHaveBeenCalledWith('/media/pic-of-the-day')
        expect(result).toBe(media)
      })
    })
  })

  describe('given there is no media (204)', () => {
    describe('when it is fetched', () => {
      it('then it returns null', async () => {
        json.mockResolvedValue(undefined)
        expect(await fetchPicOfTheDay()).toBeNull()
      })
    })
  })
})
