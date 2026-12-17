import { mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import type { Kind, MediaSummaryDto } from '@/types/media'

vi.mock('@/api', () => ({ api: { json: vi.fn<() => Promise<unknown>>().mockResolvedValue([]) } }))

const { default: PhotoViewer } = await import('../PhotoViewer.vue')

function media(mediaId: string, kind: Kind): MediaSummaryDto {
  return {
    mediaId,
    filename: `${mediaId}.mp4`,
    kind,
    gpsLatitude: null,
    gpsLongitude: null,
    gpsAltitude: null,
    takenAt: '2024-07-14T18:00:00Z',
    width: 100,
    height: 100,
    sizeBytes: 1,
    durationMilliseconds: null,
    contentType: 'video/mp4',
    assets: [],
    tags: [],
  } as MediaSummaryDto
}

function mountViewer(item: MediaSummaryDto, selectionMode = false, selected: string[] = []) {
  return mount(PhotoViewer, {
    props: { media: item, selected, selectionMode, hasPrev: false, hasNext: false },
    global: { stubs: { UButton: true, MediaInfoGlass: true, MediaInfoDetails: true } },
  })
}

describe('PhotoViewer', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    // jsdom non ha matchMedia: schermo stretto, dispositivo non touch
    vi.stubGlobal(
      'matchMedia',
      vi.fn<(query: string) => MediaQueryList>(
        (query) =>
          ({
            matches: false,
            media: query,
            addEventListener: () => {},
            removeEventListener: () => {},
          }) as unknown as MediaQueryList,
      ),
    )
  })

  describe('given the gallery is not in selection mode', () => {
    describe('when the viewer opens', () => {
      it('then it shows the download button instead of the selection one', () => {
        // when
        const wrapper = mountViewer(media('p1', 'IMAGE'))
        // then
        expect(wrapper.find('.download').exists()).toBe(true)
        expect(wrapper.find('.check').exists()).toBe(false)
      })
    })

    describe('when download is clicked', () => {
      it('then it asks to download the current media', async () => {
        // given
        const wrapper = mountViewer(media('p1', 'IMAGE'))
        // when
        await wrapper.find('.download').trigger('click')
        // then
        expect(wrapper.emitted('download')).toHaveLength(1)
      })
    })
  })

  describe('given the gallery is in selection mode', () => {
    describe('when the viewer opens on the second selected media', () => {
      it('then it shows the selection button with its position, without download', () => {
        // when
        const wrapper = mountViewer(media('p2', 'IMAGE'), true, ['p1', 'p2'])
        // then
        expect(wrapper.find('.check').text()).toBe('2')
        expect(wrapper.find('.download').exists()).toBe(false)
      })
    })
  })

  describe('given a video', () => {
    describe('when it starts playing', () => {
      it('then the date line is hidden', async () => {
        // given
        const wrapper = mountViewer(media('v1', 'VIDEO'))
        expect(wrapper.find('.summary-line').exists()).toBe(true)
        // when
        await wrapper.find('video').trigger('play')
        // then
        expect(wrapper.find('.summary-line').exists()).toBe(false)
      })
    })

    describe('when it is paused after playing', () => {
      it('then the date line is shown again', async () => {
        // given
        const wrapper = mountViewer(media('v1', 'VIDEO'))
        await wrapper.find('video').trigger('play')
        // when
        await wrapper.find('video').trigger('pause')
        // then
        expect(wrapper.find('.summary-line').exists()).toBe(true)
      })
    })

    describe('when it is playing and the viewer moves to a photo', () => {
      it('then the date line of the photo is shown', async () => {
        // given
        const wrapper = mountViewer(media('v1', 'VIDEO'))
        await wrapper.find('video').trigger('play')
        // when
        await wrapper.setProps({ media: media('p1', 'IMAGE') })
        // then
        expect(wrapper.find('.summary-line').exists()).toBe(true)
      })
    })
  })
})
