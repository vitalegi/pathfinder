import { mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { nextTick } from 'vue'
import type { Kind, MediaAssetDto, MediaSummaryDto } from '@/types/media'

vi.mock('@/api', () => ({ api: { json: vi.fn<() => Promise<unknown>>().mockResolvedValue([]) } }))

// Swiper (gesture, zoom, animazioni) sostituito da un finto: qui si verifica come il viewer lo usa
const swiper = vi.hoisted(() => ({
  create: vi.fn<(el: HTMLElement, index: number, onSettled: (index: number) => void) => void>(),
  show: vi.fn<(index: number) => void>(),
  slideNext: vi.fn<() => void>(),
  slidePrev: vi.fn<() => void>(),
  destroy: vi.fn<() => void>(),
  lockSwipe: vi.fn<(locked: boolean) => void>(),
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
      lockSwipe: swiper.lockSwipe,
    }
  },
}))

// I web component di Media Chrome non servono qui: il viewer li carica, i test guardano il DOM
vi.mock('media-chrome', () => ({}))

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
    assets: [
      { mediaAssetType: 'PREVIEW', url: `/media/preview/${mediaId}` } as MediaAssetDto,
      { mediaAssetType: 'THUMB_LARGE', url: `/media/thumb/${mediaId}` } as MediaAssetDto,
    ],
    tags: [],
    interesting: false,
    posts: [],
  } as MediaSummaryDto
}

function mountViewer(
  item: MediaSummaryDto,
  selectionMode = false,
  selected: string[] = [],
  neighbours: { prevMedia?: MediaSummaryDto; nextMedia?: MediaSummaryDto } = {},
  canDownload = true,
  extra: {
    canDelete?: boolean
    canEdit?: boolean
    canSocial?: boolean
    trash?: boolean
    lucky?: boolean
  } = {},
) {
  return mount(PhotoViewer, {
    props: {
      media: item,
      selected,
      selectionMode,
      prevMedia: neighbours.prevMedia ?? null,
      nextMedia: neighbours.nextMedia ?? null,
      canDownload,
      canDelete: false,
      ...extra,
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

  describe('given the user cannot download', () => {
    describe('when the viewer opens outside the selection', () => {
      it('then the download button is hidden', () => {
        // when
        const wrapper = mountViewer(media('p1', 'IMAGE'), false, [], {}, false)
        // then
        expect(wrapper.find('.download').exists()).toBe(false)
        expect(wrapper.find('.close').exists()).toBe(true)
      })
    })
  })

  describe('given the user can delete', () => {
    describe('when delete is clicked', () => {
      it('then it asks to delete the current media', async () => {
        // given
        const wrapper = mountViewer(media('p1', 'IMAGE'), false, [], {}, true, { canDelete: true })
        // when
        await wrapper.find('.delete').trigger('click')
        // then
        expect(wrapper.emitted('delete')).toHaveLength(1)
      })
    })
  })

  describe('given the user cannot delete', () => {
    it('then the delete button is hidden', () => {
      // when
      const wrapper = mountViewer(media('p1', 'IMAGE'))
      // then
      expect(wrapper.find('.delete').exists()).toBe(false)
    })
  })

  describe('given the user can edit', () => {
    describe('when the info panel is closed', () => {
      it('then the pencil is not among the buttons at the top', () => {
        // when
        const wrapper = mountViewer(media('p1', 'IMAGE'), false, [], {}, true, { canEdit: true })
        // then
        expect(wrapper.find('.edit').exists()).toBe(false)
      })
    })

    describe('when edit is clicked in the info panel', () => {
      it('then it asks to edit the current media', async () => {
        // given
        const wrapper = mountViewer(media('p1', 'IMAGE'), false, [], {}, true, { canEdit: true })
        await wrapper.find('.info').trigger('click')
        const panel = wrapper.findComponent({ name: 'MediaInfoGlass' })
        expect(panel.props('editable')).toBe(true)
        // when
        panel.vm.$emit('edit')
        // then
        expect(wrapper.emitted('edit')).toHaveLength(1)
      })
    })

    describe('when the media is in the trash', () => {
      it('then it cannot be edited', async () => {
        // when
        const wrapper = mountViewer(media('p1', 'IMAGE'), false, [], {}, true, {
          canEdit: true,
          trash: true,
        })
        await wrapper.find('.info').trigger('click')
        // then
        expect(wrapper.findComponent({ name: 'MediaInfoGlass' }).props('editable')).toBe(false)
      })
    })
  })

  describe('given a user who manages the social content', () => {
    describe('when the star of a media not yet interesting is pressed', () => {
      it('then it asks to mark the media as interesting', async () => {
        // given
        const wrapper = mountViewer(media('p1', 'IMAGE'), false, [], {}, true, { canSocial: true })
        // when
        await wrapper.find('.interesting').trigger('click')
        // then
        expect(wrapper.emitted('interesting')).toEqual([[true]])
        expect(wrapper.find('.interesting').attributes('aria-label')).toBe(
          'Segna come interessante',
        )
      })
    })

    describe('when the star of an interesting media is pressed', () => {
      it('then it asks to remove the mark', async () => {
        // given
        const item = { ...media('p1', 'IMAGE'), interesting: true }
        const wrapper = mountViewer(item, false, [], {}, true, { canSocial: true })
        // when
        await wrapper.find('.interesting').trigger('click')
        // then
        expect(wrapper.emitted('interesting')).toEqual([[false]])
        expect(wrapper.find('.interesting').attributes('aria-label')).toBe('Togli da interessanti')
      })
    })

    describe('when the media is in the trash', () => {
      it('then the star is not shown', () => {
        const wrapper = mountViewer(media('p1', 'IMAGE'), false, [], {}, true, {
          canSocial: true,
          trash: true,
        })

        expect(wrapper.find('.interesting').exists()).toBe(false)
      })
    })
  })

  describe('given a user who cannot manage the social content', () => {
    it('then the star is not shown', () => {
      const wrapper = mountViewer(media('p1', 'IMAGE'))

      expect(wrapper.find('.interesting').exists()).toBe(false)
    })
  })

  describe('given "Mi sento fortunato"', () => {
    describe('when "Più fortunato" is pressed', () => {
      it('then it asks for the next media', async () => {
        // given
        const wrapper = mountViewer(
          media('p1', 'IMAGE'),
          false,
          [],
          { nextMedia: media('p2', 'IMAGE') },
          true,
          {
            lucky: true,
          },
        )
        // when
        await wrapper.find('.lucky').trigger('click')
        // then
        expect(wrapper.emitted('next')).toHaveLength(1)
      })
    })

    describe('when the next media is not ready yet', () => {
      it('then "Più fortunato" is disabled', () => {
        // when
        const wrapper = mountViewer(media('p1', 'IMAGE'), false, [], {}, true, { lucky: true })
        // then
        expect(wrapper.find('.lucky').attributes('disabled')).toBeDefined()
      })
    })
  })

  describe('given another section', () => {
    it('then there is no "Più fortunato"', () => {
      // when
      const wrapper = mountViewer(media('p1', 'IMAGE'))
      // then
      expect(wrapper.find('.lucky').exists()).toBe(false)
    })
  })

  describe('given the user cannot edit', () => {
    it('then the edit button is hidden', async () => {
      // when
      const wrapper = mountViewer(media('p1', 'IMAGE'))
      await wrapper.find('.info').trigger('click')
      // then
      expect(wrapper.findComponent({ name: 'MediaInfoGlass' }).props('editable')).toBe(false)
    })
  })

  describe('given a media in the trash', () => {
    it('then it offers restore and delete forever instead of download and delete', async () => {
      // given
      const wrapper = mountViewer(media('p1', 'IMAGE'), false, [], {}, true, {
        canDelete: true,
        trash: true,
      })
      // when
      await wrapper.find('.restore').trigger('click')
      await wrapper.find('.purge').trigger('click')
      // then
      expect(wrapper.emitted('restore')).toHaveLength(1)
      expect(wrapper.emitted('purge')).toHaveLength(1)
      expect(wrapper.find('.download').exists()).toBe(false)
      expect(wrapper.find('.delete').exists()).toBe(false)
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

  describe('given a video next to the current media', () => {
    describe('when the viewer opens', () => {
      it('then the neighbour is already a video, not yet loaded, covered by its poster until it plays', () => {
        // given
        const neighbour = media('v2', 'VIDEO')
        // when
        const wrapper = mountViewer(media('p1', 'IMAGE'), false, [], { nextMedia: neighbour })
        // then
        const video = wrapper.find('[data-media-id="v2"] video')
        expect(video.exists()).toBe(true)
        // poster di Media Chrome (nascosto solo all'evento playing), non quello del <video>, che iOS
        // toglie appena il video inizia a caricare lasciando un fotogramma vuoto
        expect(video.attributes('poster')).toBeUndefined()
        const poster = wrapper.find('[data-media-id="v2"] media-controller media-poster-image')
        expect(poster.attributes('slot')).toBe('poster')
        expect(poster.attributes('src')).toBe('/media/thumb/v2')
        expect(video.attributes('preload')).toBe('none')
        expect(wrapper.find('[data-media-id="v2"] img').exists()).toBe(false)
      })
    })

    describe('when the viewer moves to it', () => {
      it('then the same video element starts playing and the previous one is paused', async () => {
        // given
        const play = vi.spyOn(HTMLMediaElement.prototype, 'play').mockImplementation(function (
          this: HTMLMediaElement,
        ) {
          played.push(this.closest('[data-media-id]')?.getAttribute('data-media-id') ?? '')
          return Promise.resolve()
        })
        const played: string[] = []
        const paused: string[] = []
        vi.spyOn(HTMLMediaElement.prototype, 'pause').mockImplementation(function (
          this: HTMLMediaElement,
        ) {
          paused.push(this.closest('[data-media-id]')?.getAttribute('data-media-id') ?? '')
        })
        const v1 = media('v1', 'VIDEO')
        const v2 = media('v2', 'VIDEO')
        const wrapper = mountViewer(v1, false, [], { nextMedia: v2 })
        await nextTick()
        const element = wrapper.find('[data-media-id="v2"] video').element
        played.length = 0
        // when
        await wrapper.setProps({ media: v2, prevMedia: v1, nextMedia: null })
        await nextTick()
        // then
        expect(play).toHaveBeenCalled()
        expect(played).toEqual(['v2'])
        expect(paused).toContain('v1')
        expect(wrapper.find('[data-media-id="v2"] video').element).toBe(element)
      })
    })
  })

  describe('given a video', () => {
    describe('when a touch starts on its controls', () => {
      it('then swipes are locked until the touch ends, so dragging the progress bar does not change media', async () => {
        // given
        const wrapper = mountViewer(media('v1', 'VIDEO'))
        // when
        await wrapper.find('media-controller media-control-bar').trigger('pointerdown')
        // then
        expect(swiper.lockSwipe).toHaveBeenLastCalledWith(true)
        // when
        window.dispatchEvent(new Event('pointerup'))
        // then
        expect(swiper.lockSwipe).toHaveBeenLastCalledWith(false)
        expect(wrapper.find('media-controller video[slot="media"]').exists()).toBe(true)
      })
    })

    describe('when the browser cancels the pointer while the finger is still on its controls', () => {
      it('then swipes stay locked until the touch ends', async () => {
        // given
        const wrapper = mountViewer(media('v1', 'VIDEO'))
        await wrapper.find('media-controller media-control-bar').trigger('pointerdown')
        // when
        window.dispatchEvent(new Event('pointercancel'))
        // then
        expect(swiper.lockSwipe).toHaveBeenLastCalledWith(true)
        // when
        window.dispatchEvent(new Event('touchend'))
        // then
        expect(swiper.lockSwipe).toHaveBeenLastCalledWith(false)
      })
    })

    describe('when a touch on its controls is cancelled', () => {
      it('then swipes are unlocked', async () => {
        // given
        const wrapper = mountViewer(media('v1', 'VIDEO'))
        await wrapper.find('media-controller media-control-bar').trigger('pointerdown')
        // when
        window.dispatchEvent(new Event('touchcancel'))
        // then
        expect(swiper.lockSwipe).toHaveBeenLastCalledWith(false)
      })
    })

    describe('when a touch starts on the video', () => {
      it('then swipes stay allowed', async () => {
        // given
        const wrapper = mountViewer(media('v1', 'VIDEO'))
        // when
        await wrapper.find('video').trigger('pointerdown')
        // then
        expect(swiper.lockSwipe).not.toHaveBeenCalledWith(true)
      })
    })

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
