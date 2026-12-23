import { DOMWrapper, flushPromises, mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it } from 'vitest'
import ui from '@nuxt/ui/vue-plugin'
import type { SocialPostSummaryDto } from '@/types/media'
import PostPicker from '../PostPicker.vue'

const posts = [
  { postId: 'p1', title: 'Estate', status: 'PUBLISHED', publishDate: '2025-08-01', mediaCount: 3 },
  { postId: 'p2', title: 'Natale', status: 'DRAFT', publishDate: null, mediaCount: 1 },
] as SocialPostSummaryDto[]

async function openPicker(extra: { publishedCount?: number; preferredPostId?: string } = {}) {
  const wrapper = mount(PostPicker, {
    props: { open: true, count: 2, posts, publishedCount: 0, ...extra },
    attachTo: document.body,
    global: { plugins: [ui] },
  })
  await flushPromises()
  return { wrapper, page: new DOMWrapper(document.body) }
}

describe('PostPicker', () => {
  beforeEach(() => {
    document.body.innerHTML = ''
  })

  describe('given some media already published', () => {
    it('then it warns before adding them', async () => {
      const { page } = await openPicker({ publishedCount: 1 })

      expect(page.find('[data-test="published-warning"]').text()).toContain(
        '1 dei media scelti è già stato pubblicato',
      )
    })
  })

  describe('given media never published', () => {
    it('then there is no warning', async () => {
      const { page } = await openPicker()

      expect(page.find('[data-test="published-warning"]').exists()).toBe(false)
    })
  })

  describe('when "Nuovo post" is chosen', () => {
    it('then it asks to create a post', async () => {
      const { wrapper, page } = await openPicker()

      await page.find('[data-test="new-post"]').trigger('click')

      expect(wrapper.emitted('create')).toHaveLength(1)
    })
  })

  describe('when an existing post is chosen', () => {
    it('then it asks to add the media to that post', async () => {
      const { wrapper, page } = await openPicker()

      await page.find('[data-test="post-p2"]').trigger('click')

      expect(wrapper.emitted('add')).toEqual([['p2']])
    })
  })

  describe('given the post the gallery was opened from', () => {
    it('then that post comes first, then drafts and posts to publish, published last', async () => {
      const { page } = await openPicker({ preferredPostId: 'p1' })

      const order = page.findAll('[data-test^="post-p"]').map((b) => b.attributes('data-test'))
      expect(order).toEqual(['post-p1', 'post-p2'])
    })

    it('then without it the published posts come last', async () => {
      const { page } = await openPicker()

      const order = page.findAll('[data-test^="post-p"]').map((b) => b.attributes('data-test'))
      expect(order).toEqual(['post-p2', 'post-p1'])
    })
  })
})
