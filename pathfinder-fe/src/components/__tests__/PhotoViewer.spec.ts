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

function mountViewer(item: MediaSummaryDto) {
  return mount(PhotoViewer, {
    props: { media: item, selected: [], hasPrev: false, hasNext: false },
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
