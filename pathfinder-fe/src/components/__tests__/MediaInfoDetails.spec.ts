import { mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import type { MediaSummaryDto } from '@/types/media'

vi.mock('@/api', () => ({ api: { json: vi.fn<() => Promise<unknown>>() } }))

const { default: MediaInfoDetails } = await import('../MediaInfoDetails.vue')
const { useSessionStore } = await import('@/stores/session')

const media = {
  mediaId: 'm1',
  filename: 'IMG_1.jpg',
  kind: 'IMAGE',
  takenAt: null,
  width: null,
  height: null,
  sizeBytes: null,
  durationMilliseconds: null,
  contentType: null,
  gpsLatitude: null,
  gpsLongitude: null,
  gpsAltitude: null,
  assets: [],
  tags: [],
  interesting: false,
  posts: [{ postId: 'p1', title: 'Estate', status: 'PUBLISHED', publishDate: '2025-08-01' }],
} as unknown as MediaSummaryDto

describe('MediaInfoDetails', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
  })

  describe('given a media already published and a user who manages the social content', () => {
    it('then the history of its posts is shown', () => {
      useSessionStore().permissions = ['VIEW_MEDIA', 'MANAGE_SOCIAL']

      const wrapper = mount(MediaInfoDetails, { props: { media, tags: [] } })

      expect(wrapper.find('[data-test="post-history"]').text()).toContain(
        'Pubblicato il 1 ago 2025 · Estate',
      )
    })
  })

  describe('given a user who cannot manage the social content', () => {
    it('then the history is not shown', () => {
      useSessionStore().permissions = ['VIEW_MEDIA']

      const wrapper = mount(MediaInfoDetails, { props: { media, tags: [] } })

      expect(wrapper.find('[data-test="post-history"]').exists()).toBe(false)
    })
  })
})
