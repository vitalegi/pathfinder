import { DOMWrapper, flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import ui from '@nuxt/ui/vue-plugin'
import type { MediaSummaryDto, SocialPostDto, UpdateSocialPostRequest } from '@/types/media'
import { dateKeyInRome } from '@/utils/onThisDay'
import { createMemoryHistory, createRouter, type Router } from 'vue-router'
import type { MockInstance } from 'vitest'

const json = vi.fn<(path: string, init?: { method?: string; body?: unknown }) => Promise<unknown>>()
vi.mock('@/api', () => ({
  api: { json: (path: string, init?: { method?: string; body?: unknown }) => json(path, init) },
}))

const Empty = { template: '<div />' }
function makeRouter() {
  return createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', name: 'home', component: Empty },
      { path: '/social', name: 'social', component: Empty },
      { path: '/social/posts', name: 'social-posts', component: Empty },
      { path: '/social/posts/:postId/:mediaId?', name: 'social-post', component: Empty },
    ],
  })
}
let router: Router
let push: MockInstance<Router['push']>

const { default: SocialPostView } = await import('../SocialPostView.vue')
const { useMediaStore } = await import('@/stores/media')

function media(mediaId: string): MediaSummaryDto {
  return {
    mediaId,
    filename: `${mediaId}.jpg`,
    kind: 'IMAGE',
    assets: [],
    tags: [],
    posts: [],
    interesting: true,
  } as unknown as MediaSummaryDto
}

let post: SocialPostDto

function sentUpdate(): UpdateSocialPostRequest {
  const call = json.mock.calls.find(([, init]) => init?.method === 'PUT')
  return call![1]!.body as UpdateSocialPostRequest
}

async function mountView() {
  const wrapper = mount(SocialPostView, {
    props: { postId: 'p1' },
    attachTo: document.body,
    global: {
      plugins: [ui, router],
      stubs: {
        GalleryToolbar: true,
        SocialTabs: true,
        PhotoViewer: true,
        ShareDialog: {
          props: ['open', 'media', 'caption'],
          template:
            '<div v-if="open" data-test="share-dialog" :data-ids="media.map((m) => m.mediaId).join()" :data-caption="caption" />',
        },
      },
    },
  })
  await flushPromises()
  return { wrapper, page: new DOMWrapper(document.body) }
}

describe('SocialPostView', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    document.body.innerHTML = ''
    json.mockReset()
    router = makeRouter()
    push = vi.spyOn(router, 'push').mockResolvedValue(undefined)
    post = {
      postId: 'p1',
      title: 'Estate',
      caption: '',
      publishDate: null,
      status: 'READY',
      tags: [
        { tagId: 'album', value: 'Valmalenco' },
        { tagId: 'album', value: 'Sondrio' },
      ],
      media: [media('a'), media('b'), media('c')],
    }
    json.mockImplementation(async (path, init) => {
      if (path === '/tags') return []
      if (init?.method === 'PUT') {
        const body = init.body as UpdateSocialPostRequest
        post = {
          ...post,
          ...body,
          media: body.mediaIds.map((id) => media(id)),
        }
      }
      return post
    })
  })

  describe('given a post', () => {
    it('then it shows its media in order', async () => {
      const { page } = await mountView()

      const order = page.findAll('[data-test="post-media"]').map((m) => m.attributes('data-id'))
      expect(order).toEqual(['a', 'b', 'c'])
      expect((page.find('input[data-test="title"]').element as HTMLInputElement).value).toBe(
        'Estate',
      )
    })

    describe('when a media is moved forward and the post is saved', () => {
      it('then the new order is saved', async () => {
        const { page } = await mountView()

        await page.find('[data-test="move-next-a"]').trigger('click')
        await page.find('[data-test="save"]').trigger('click')
        await flushPromises()

        expect(sentUpdate().mediaIds).toEqual(['b', 'a', 'c'])
      })
    })

    describe('when a media is taken out and the post is saved', () => {
      it('then the post keeps the other media', async () => {
        const { page } = await mountView()

        await page.find('[data-test="remove-b"]').trigger('click')
        await page.find('[data-test="save"]').trigger('click')
        await flushPromises()

        expect(sentUpdate().mediaIds).toEqual(['a', 'c'])
      })
    })

    describe('when a post to publish is marked as published', () => {
      it('then it is saved as published today', async () => {
        const { page } = await mountView()

        await page.find('[data-test="status-PUBLISHED"]').trigger('click')
        await flushPromises()

        expect(sentUpdate()).toMatchObject({
          status: 'PUBLISHED',
          publishDate: dateKeyInRome(new Date()),
          title: 'Estate',
        })
      })
    })

    describe('when "Condividi" is pressed', () => {
      it('then it shares the media in the order shown, with the caption', async () => {
        // given
        const { page } = await mountView()
        await page.find('[data-test="move-next-a"]').trigger('click')
        await page.find('textarea[data-test="caption"]').setValue('Tramonto sul lago')
        // when
        await page.find('[data-test="share-post"]').trigger('click')
        // then
        const dialog = page.find('[data-test="share-dialog"]')
        expect(dialog.attributes('data-ids')).toBe('b,a,c')
        expect(dialog.attributes('data-caption')).toBe('Tramonto sul lago')
      })
    })

    describe('when "+" is pressed', () => {
      it('then the gallery opens from scratch, filtered by the tags of the post', async () => {
        useMediaStore().items = [media('z')]
        const { page } = await mountView()

        await page.find('[data-test="add-media"]').trigger('click')
        await flushPromises()

        expect(useMediaStore().items).toEqual([])
        expect(push).toHaveBeenCalledWith({
          name: 'home',
          query: {
            sort: 'desc',
            tags: JSON.stringify([{ tagId: 'album', values: ['Valmalenco', 'Sondrio'] }]),
            addTo: 'p1',
          },
        })
      })
    })
  })

  describe('given a post that does not exist', () => {
    it('then it says so', async () => {
      json.mockImplementation(async (path) => {
        if (path === '/tags') return []
        throw new Error('404')
      })

      const { page } = await mountView()

      expect(page.text()).toContain('Post non trovato')
    })
  })
})
