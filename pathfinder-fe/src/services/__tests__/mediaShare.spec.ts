import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import type { MediaAssetDto, MediaSummaryDto } from '@/types/media'
import { prepareShareFiles, shareFiles, shareFileName } from '../mediaShare'

function media(mediaId: string, filename: string, original: string | null): MediaSummaryDto {
  const assets = [
    {
      mediaAssetType: 'PREVIEW',
      url: `/media/preview/${mediaId}.jpg`,
      storagePath: `preview/${mediaId}.jpg`,
      contentType: 'image/jpeg',
    } as MediaAssetDto,
  ]
  if (original)
    assets.push({
      mediaAssetType: 'ORIGINAL',
      url: `/media/original/${original}`,
      storagePath: `v4/original/${original}`,
      contentType: original.endsWith('.mp4') ? 'video/mp4' : 'image/jpeg',
    } as MediaAssetDto)
  return { mediaId, filename, kind: 'IMAGE', assets } as MediaSummaryDto
}

const fetchMock = vi.fn<typeof fetch>()

function setNavigator(share: ((data: ShareData) => Promise<void>) | undefined, canShare: boolean) {
  Object.defineProperty(navigator, 'share', { value: share, configurable: true })
  Object.defineProperty(navigator, 'canShare', {
    value: share ? () => canShare : undefined,
    configurable: true,
  })
}

describe('mediaShare', () => {
  beforeEach(() => {
    fetchMock.mockReset()
    vi.stubGlobal('fetch', fetchMock)
  })
  afterEach(() => {
    vi.unstubAllGlobals()
    setNavigator(undefined, false)
  })

  describe('given the name of a shared file', () => {
    it('then it is the source name with the extension of the converted file', () => {
      expect(shareFileName(media('a', 'IMG_1.HEIC', 'abc.jpg'), 0, 1)).toBe('IMG_1.jpg')
    })

    it('then with several files the position comes first, so they keep the order', () => {
      expect(shareFileName(media('a', 'IMG_1.HEIC', 'abc.jpg'), 2, 12)).toBe('03_IMG_1.jpg')
      expect(shareFileName(media('b', 'VID.MOV', 'def.mp4'), 0, 3)).toBe('1_VID.mp4')
    })
  })

  describe('given some media to share', () => {
    describe('when the files are prepared', () => {
      it('then it downloads the originals in order, reporting the progress', async () => {
        // given
        fetchMock.mockImplementation(
          async (url) => new Response(String(url), { headers: { 'content-type': 'image/jpeg' } }),
        )
        const progress: number[] = []
        // when
        const files = await prepareShareFiles(
          [media('a', 'IMG_1.HEIC', 'abc.jpg'), media('b', 'IMG_2.jpg', 'def.jpg')],
          (done) => progress.push(done),
        )
        // then
        expect(fetchMock.mock.calls.map((c) => c[0])).toEqual([
          '/media/original/abc.jpg',
          '/media/original/def.jpg',
        ])
        expect(files.map((f) => f.name)).toEqual(['1_IMG_1.jpg', '2_IMG_2.jpg'])
        expect(files.map((f) => f.type)).toEqual(['image/jpeg', 'image/jpeg'])
        expect(await files[1]!.text()).toBe('/media/original/def.jpg')
        expect(progress).toEqual([1, 2])
      })

      it('then a media without the original uses the preview', async () => {
        fetchMock.mockResolvedValue(new Response('x'))

        await prepareShareFiles([media('a', 'IMG_1.jpg', null)])

        expect(fetchMock.mock.calls[0]![0]).toBe('/media/preview/a.jpg')
      })
    })

    describe('when a download fails', () => {
      it('then it stops with an error naming the file', async () => {
        fetchMock.mockResolvedValue(new Response('no', { status: 403 }))

        await expect(prepareShareFiles([media('a', 'IMG_1.jpg', 'abc.jpg')])).rejects.toThrow(
          'IMG_1.jpg',
        )
      })
    })
  })

  describe('given files ready to share', () => {
    const files = [new File(['1'], '1_a.jpg', { type: 'image/jpeg' })]

    describe('when the browser can share files', () => {
      it('then it opens the system share sheet with the files', async () => {
        // given
        const share = vi.fn<(data: ShareData) => Promise<void>>().mockResolvedValue()
        setNavigator(share, true)
        // when
        const outcome = await shareFiles(files)
        // then
        expect(share).toHaveBeenCalledWith({ files })
        expect(outcome).toBe('shared')
      })

      it('then closing the share sheet is not an error', async () => {
        setNavigator(
          vi
            .fn<(data: ShareData) => Promise<void>>()
            .mockRejectedValue(new DOMException('cancelled', 'AbortError')),
          true,
        )

        expect(await shareFiles(files)).toBe('cancelled')
      })
    })

    describe('when the browser cannot share files', () => {
      it('then it downloads them one by one', async () => {
        // given
        setNavigator(undefined, false)
        const createObjectURL = vi.fn<(blob: Blob) => string>().mockReturnValue('blob:1')
        vi.stubGlobal('URL', { createObjectURL, revokeObjectURL: vi.fn<(url: string) => void>() })
        const click = vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(() => {})
        // when
        const outcome = await shareFiles(files)
        // then
        expect(outcome).toBe('downloaded')
        expect(createObjectURL).toHaveBeenCalledWith(files[0])
        expect(click).toHaveBeenCalledTimes(1)
        expect((click.mock.contexts[0] as HTMLAnchorElement).download).toBe('1_a.jpg')
        click.mockRestore()
      })
    })
  })
})
