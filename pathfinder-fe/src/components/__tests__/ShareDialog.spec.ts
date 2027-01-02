import { DOMWrapper, flushPromises, mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import ui from '@nuxt/ui/vue-plugin'
import type { MediaSummaryDto } from '@/types/media'
import type { ShareOutcome } from '@/services/mediaShare'

const prepareShareFiles =
  vi.fn<(media: MediaSummaryDto[], onProgress?: (done: number) => void) => Promise<File[]>>()
const shareFiles = vi.fn<(files: File[]) => Promise<ShareOutcome>>()
vi.mock('@/services/mediaShare', () => ({ prepareShareFiles, shareFiles }))

const { default: ShareDialog } = await import('../ShareDialog.vue')

const media = [{ mediaId: 'a' }, { mediaId: 'b' }] as MediaSummaryDto[]
const files = [new File(['1'], '1_a.jpg'), new File(['2'], '2_b.jpg')]

async function openDialog(caption?: string) {
  const wrapper = mount(ShareDialog, {
    props: { open: true, media, caption },
    attachTo: document.body,
    global: { plugins: [ui] },
  })
  await flushPromises()
  return { wrapper, page: new DOMWrapper(document.body) }
}

describe('ShareDialog', () => {
  beforeEach(() => {
    document.body.innerHTML = ''
    prepareShareFiles.mockReset()
    shareFiles.mockReset()
  })

  describe('given the dialog is opened', () => {
    describe('when the files are still downloading', () => {
      it('then it shows the progress and sharing is not possible yet', async () => {
        // given
        prepareShareFiles.mockImplementation((_media, onProgress) => {
          onProgress?.(1)
          return new Promise(() => {})
        })
        // when
        const { page } = await openDialog()
        // then
        expect(prepareShareFiles.mock.calls[0]![0]).toEqual(media)
        expect(page.text()).toContain('1/2')
        expect(page.find('[data-test="share"]').attributes('disabled')).toBeDefined()
      })
    })

    describe('when the files are ready and "Condividi" is tapped', () => {
      it('then it shares the prepared files', async () => {
        // given
        prepareShareFiles.mockResolvedValue(files)
        shareFiles.mockResolvedValue('shared')
        const { page } = await openDialog()
        // when
        await page.find('[data-test="share"]').trigger('click')
        await flushPromises()
        // then
        expect(shareFiles).toHaveBeenCalledWith(files)
      })
    })

    describe('when a download fails', () => {
      it('then it shows the error and "Riprova" downloads again', async () => {
        // given
        prepareShareFiles.mockRejectedValueOnce(new Error('Download non riuscito: IMG_1.jpg'))
        prepareShareFiles.mockResolvedValueOnce(files)
        const { page } = await openDialog()
        expect(page.text()).toContain('Download non riuscito: IMG_1.jpg')
        // when
        await page.find('[data-test="retry"]').trigger('click')
        await flushPromises()
        // then
        expect(prepareShareFiles).toHaveBeenCalledTimes(2)
        expect(page.find('[data-test="share"]').attributes('disabled')).toBeUndefined()
      })
    })
  })

  describe('given a post with a caption', () => {
    it('then "Copia didascalia" copies it to the clipboard', async () => {
      // given
      prepareShareFiles.mockResolvedValue(files)
      const writeText = vi.fn<(text: string) => Promise<void>>().mockResolvedValue()
      Object.defineProperty(navigator, 'clipboard', { value: { writeText }, configurable: true })
      const { page } = await openDialog('Tramonto sul lago')
      // when
      await page.find('[data-test="copy-caption"]').trigger('click')
      await flushPromises()
      // then
      expect(writeText).toHaveBeenCalledWith('Tramonto sul lago')
      expect(page.find('[data-test="copy-caption"]').text()).toContain('Copiata')
    })
  })

  describe('given media without a caption', () => {
    it('then there is no "Copia didascalia"', async () => {
      prepareShareFiles.mockResolvedValue(files)

      const { page } = await openDialog()

      expect(page.find('[data-test="copy-caption"]').exists()).toBe(false)
    })
  })
})
