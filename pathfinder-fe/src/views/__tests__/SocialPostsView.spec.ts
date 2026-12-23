import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import ui from '@nuxt/ui/vue-plugin'
import { createMemoryHistory, createRouter } from 'vue-router'
import type { SocialPostSummaryDto } from '@/types/media'

const json = vi.fn<(path: string) => Promise<unknown>>()
vi.mock('@/api', () => ({ api: { json: (path: string) => json(path) } }))

const { default: SocialPostsView } = await import('../SocialPostsView.vue')

const Empty = { template: '<div />' }
const router = createRouter({
  history: createMemoryHistory(),
  routes: [
    { path: '/social', name: 'social', component: Empty },
    { path: '/social/posts', name: 'social-posts', component: Empty },
    { path: '/social/posts/:postId/:mediaId?', name: 'social-post', component: Empty },
  ],
})

async function mountView() {
  const wrapper = mount(SocialPostsView, {
    global: { plugins: [ui, router], stubs: { GalleryToolbar: true, SocialTabs: true } },
  })
  await flushPromises()
  return wrapper
}

describe('SocialPostsView', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    json.mockReset()
  })

  describe('given posts in different states', () => {
    it('then they are shown by state, with the number of media and a link to the detail', async () => {
      json.mockResolvedValue([
        {
          postId: 'p1',
          title: 'Estate',
          status: 'PUBLISHED',
          publishDate: '2025-08-01',
          mediaCount: 3,
          cover: null,
        },
        {
          postId: 'p2',
          title: 'Natale',
          status: 'DRAFT',
          publishDate: null,
          mediaCount: 1,
          cover: null,
        },
      ] as SocialPostSummaryDto[])

      const wrapper = await mountView()

      const groups = wrapper.findAll('[data-test="post-group"]').map((g) => g.find('h2').text())
      expect(groups).toEqual(['Bozze', 'Pubblicati'])
      const card = wrapper.find('[data-test="post-card-p1"]')
      expect(card.text()).toContain('Estate')
      expect(card.text()).toContain('3 media')
      expect(card.text()).toContain('1 ago 2025')
      expect(card.attributes('href')).toBe('/social/posts/p1')
    })
  })

  describe('given no post', () => {
    it('then it explains how to create one', async () => {
      json.mockResolvedValue([])

      const wrapper = await mountView()

      expect(wrapper.text()).toContain('Nessun post')
    })
  })
})
