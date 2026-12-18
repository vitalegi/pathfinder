import { mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { nextTick } from 'vue'
import type { Kind, MediaSummaryDto } from '@/types/media'

vi.mock('@/api', () => ({ api: { json: vi.fn<() => Promise<unknown>>().mockResolvedValue([]) } }))

// Swiper (gesture, zoom, animazioni) sostituito da un finto: qui si verifica come il viewer lo usa
const swiper = vi.hoisted(() => ({
  create: vi.fn<(el: HTMLElement, index: number, onSettled: (index: number) => void) => void>(),
  show: vi.fn<(index: number) => void>(),
  slideNext: vi.fn<() => void>(),
  slidePrev: vi.fn<() => void>(),
  destroy: vi.fn<() => void>(),
  onSettled: (_index: number) => {},
}))
vi.mock('@/utils/mediaSwiper', () => ({
  createMediaSwiper: (el: HTMLElement, index: number, onSettled: (index: number) => void) => {
    swiper.create(el, index, onSettled)
    swiper.onSettled = onSettled
    return {
      show: swiper.show,
      slideNext: swiper.slideNext,
      slidePrev: swiper.slidePrev,
      destroy: swiper.destroy,
    }
  },
}))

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

function mountViewer(
  item: MediaSummaryDto,
  selectionMode = false,
  selected: string[] = [],
  neighbours: { prevMedia?: MediaSummaryDto; nextMedia?: MediaSummaryDto } = {},
) {
  return mount(PhotoViewer, {
    props: {
      media: item,
      selected,
      selectionMode,
      prevMedia: neighbours.prevMedia ?? null,
      nextMedia: neighbours.nextMedia ?? null,
    },
    global: { stubs: { UButton: true, MediaInfoGlass: true, MediaInfoDetails: true } },
  })
}

describe('PhotoViewer', () => {
  beforeEach(() => {
    vi.clearAllMocks()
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

  describe('given a media with a previous and a next one', () => {
    const neighbours = { prevMedia: media('p1', 'IMAGE'), nextMedia: media('p3', 'IMAGE') }

    describe('when the viewer opens', () => {
      it('then the three media are slides in order and the swiper starts on the middle one', () => {
        // when
        const wrapper = mountViewer(media('p2', 'IMAGE'), false, [], neighbours)
        // then
        const slides = wrapper.findAll('.swiper-slide')
        expect(slides.map((s) => s.attributes('data-media-id'))).toEqual(['p1', 'p2', 'p3'])
        expect(swiper.create).toHaveBeenCalledWith(expect.any(HTMLElement), 1, expect.any(Function))
      })
    })

    describe('when the swiper settles on the next slide', () => {
      it('then it asks for the next media', () => {
        // given
        const wrapper = mountViewer(media('p2', 'IMAGE'), false, [], neighbours)
        // when
        swiper.onSettled(2)
        // then
        expect(wrapper.emitted('next')).toHaveLength(1)
        expect(wrapper.emitted('prev')).toBeUndefined()
      })
    })

    describe('when the swiper settles on the previous slide', () => {
      it('then it asks for the previous media', () => {
        // given
        const wrapper = mountViewer(media('p2', 'IMAGE'), false, [], neighbours)
        // when
        swiper.onSettled(0)
        // then
        expect(wrapper.emitted('prev')).toHaveLength(1)
        expect(wrapper.emitted('next')).toBeUndefined()
      })
    })

    describe('when the swiper settles back on the same slide', () => {
      it('then the media does not change', () => {
        // given
        const wrapper = mountViewer(media('p2', 'IMAGE'), false, [], neighbours)
        // when
        swiper.onSettled(1)
        // then
        expect(wrapper.emitted('prev')).toBeUndefined()
        expect(wrapper.emitted('next')).toBeUndefined()
      })
    })

    describe('when the next arrow is clicked', () => {
      it('then the swiper slides to the next media', async () => {
        // given
        const wrapper = mountViewer(media('p2', 'IMAGE'), false, [], neighbours)
        // when
        await wrapper.find('.nav.next').trigger('click')
        // then
        expect(swiper.slideNext).toHaveBeenCalledTimes(1)
      })
    })

    describe('when the parent moves to the next media', () => {
      it('then the swiper jumps to the new current slide', async () => {
        // given
        const wrapper = mountViewer(media('p2', 'IMAGE'), false, [], neighbours)
        // when
        await wrapper.setProps({
          media: media('p3', 'IMAGE'),
          prevMedia: media('p2', 'IMAGE'),
          nextMedia: null,
        })
        await nextTick()
        // then
        const slides = wrapper.findAll('.swiper-slide')
        expect(slides.map((s) => s.attributes('data-media-id'))).toEqual(['p2', 'p3'])
        expect(swiper.show).toHaveBeenLastCalledWith(1)
      })
    })
  })

  describe('given the first media', () => {
    describe('when the viewer opens', () => {
      it('then the swiper starts on the first slide, without a previous one', () => {
        // when
        const wrapper = mountViewer(media('p1', 'IMAGE'), false, [], {
          nextMedia: media('p2', 'IMAGE'),
        })
        // then
        expect(wrapper.findAll('.swiper-slide')).toHaveLength(2)
        expect(swiper.create).toHaveBeenCalledWith(expect.any(HTMLElement), 0, expect.any(Function))
        expect(wrapper.find('.nav.prev').exists()).toBe(false)
      })
    })
  })

  describe('given the viewer is closed', () => {
    it('then the swiper is destroyed', () => {
      // given
      const wrapper = mountViewer(media('p1', 'IMAGE'))
      // when
      wrapper.unmount()
      // then
      expect(swiper.destroy).toHaveBeenCalledTimes(1)
    })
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
