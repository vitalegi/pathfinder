import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'
import ui from '@nuxt/ui/vue-plugin'
import HomeView from '../HomeView.vue'
import { useAuthStore } from '@/stores/auth'

const GalleryStub = {
  name: 'GalleryView',
  props: ['mediaId'],
  template: '<div class="gallery-stub">galleria {{ mediaId }}</div>',
}

async function mountAt(path: string) {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', name: 'home', component: HomeView },
      { path: '/gallery/:mediaId', name: 'gallery-media', component: HomeView, props: true },
    ],
  })
  await router.push(path)
  const wrapper = mount(HomeView, {
    props: router.currentRoute.value.params.mediaId
      ? { mediaId: String(router.currentRoute.value.params.mediaId) }
      : {},
    global: { plugins: [router, ui], stubs: { GalleryView: GalleryStub } },
  })
  await flushPromises()
  return wrapper
}

describe('HomeView', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
  })

  describe('given no session', () => {
    it('then the landing is shown instead of the gallery', async () => {
      const wrapper = await mountAt('/')

      expect(wrapper.text()).toContain('Accedi')
      expect(wrapper.find('.gallery-stub').exists()).toBe(false)
    })

    describe('when the login button is pressed', () => {
      it('then the SSO starts without a page to reopen', async () => {
        const login = vi.spyOn(useAuthStore(), 'login').mockResolvedValue()
        const wrapper = await mountAt('/')

        await wrapper.get('[data-test="login"]').trigger('click')

        expect(login).toHaveBeenCalledWith({})
      })
    })

    describe('when the landing was opened in place of a protected page', () => {
      it('then the SSO reopens that page afterwards', async () => {
        const login = vi.spyOn(useAuthStore(), 'login').mockResolvedValue()
        const wrapper = await mountAt('/?redirect=%2Fgallery%2Fm42')

        await wrapper.get('[data-test="login"]').trigger('click')

        expect(login).toHaveBeenCalledWith({ redirectTo: '/gallery/m42' })
      })
    })

    describe('when the session has just expired', () => {
      it('then the landing says so', async () => {
        const wrapper = await mountAt('/?expired=1')

        expect(wrapper.text()).toContain('Sessione scaduta')
      })
    })
  })

  describe('given a session', () => {
    it('then the gallery is shown, with the media of the viewer', async () => {
      useAuthStore().accessToken = 'token'

      const wrapper = await mountAt('/gallery/m42')

      expect(wrapper.get('.gallery-stub').text()).toBe('galleria m42')
      expect(wrapper.find('[data-test="login"]').exists()).toBe(false)
    })
  })
})
