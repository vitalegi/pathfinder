import { mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import type { MediaSummaryDto } from '@/types/media'

vi.mock('@/api', () => ({ api: { json: vi.fn<() => Promise<unknown>>() } }))

const { default: PhotoCell } = await import('../PhotoCell.vue')
const { useSessionStore } = await import('@/stores/session')

function item(interesting: boolean, posts: unknown[] = []): MediaSummaryDto {
  return {
    mediaId: 'm1',
    filename: 'a.jpg',
    kind: 'IMAGE',
    assets: [],
    tags: [],
    interesting,
    posts,
  } as unknown as MediaSummaryDto
}

function mountCell(media: MediaSummaryDto, dimUsed = false) {
  return mount(PhotoCell, {
    props: { item: media, selectionMode: false, isSelected: false, selectionIndex: null, dimUsed },
    global: { stubs: { UButton: true, UIcon: true } },
  })
}

describe('PhotoCell', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
  })

  describe('given a user who manages the social content', () => {
    beforeEach(() => {
      useSessionStore().permissions = ['VIEW_MEDIA', 'MANAGE_SOCIAL']
    })

    it('then an interesting media shows the star badge', () => {
      expect(mountCell(item(true)).find('[data-test="interesting-badge"]').exists()).toBe(true)
    })

    it('then a media already published shows the "published" badge', () => {
      const published = item(false, [{ postId: 'p', title: 'x', status: 'PUBLISHED' }])
      const draft = item(false, [{ postId: 'p', title: 'x', status: 'DRAFT' }])

      expect(mountCell(published).find('[data-test="published-badge"]').exists()).toBe(true)
      expect(mountCell(draft).find('[data-test="published-badge"]').exists()).toBe(false)
    })

    it('then a media in a post not yet published shows the "in a post" badge instead', () => {
      const draft = mountCell(item(false, [{ postId: 'p', title: 'x', status: 'DRAFT' }]))
      const published = mountCell(
        item(false, [
          { postId: 'p', title: 'x', status: 'READY' },
          { postId: 'q', title: 'y', status: 'PUBLISHED' },
        ]),
      )

      expect(draft.find('[data-test="in-post-badge"]').exists()).toBe(true)
      expect(published.find('[data-test="in-post-badge"]').exists()).toBe(false)
      expect(mountCell(item(true)).find('[data-test="in-post-badge"]').exists()).toBe(false)
    })

    it('then, where asked (Social section), a media already in a post is dimmed', () => {
      const inPost = item(true, [{ postId: 'p', title: 'x', status: 'DRAFT' }])

      expect(mountCell(inPost, true).classes()).toContain('used')
      expect(mountCell(item(true), true).classes()).not.toContain('used')
      expect(mountCell(inPost, false).classes()).not.toContain('used')
    })

    it('then a media not interesting has no badge', () => {
      expect(mountCell(item(false)).find('[data-test="interesting-badge"]').exists()).toBe(false)
    })
  })

  describe('given a user who cannot manage the social content', () => {
    it('then no badge is shown, even on an interesting media', () => {
      useSessionStore().permissions = ['VIEW_MEDIA']

      expect(mountCell(item(true)).find('[data-test="interesting-badge"]').exists()).toBe(false)
    })
  })
})
