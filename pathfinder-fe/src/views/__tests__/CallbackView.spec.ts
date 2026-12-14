import { flushPromises, mount, type VueWrapper } from '@vue/test-utils'
import ui from '@nuxt/ui/vue-plugin'
import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter, type Router } from 'vue-router'
import CallbackView from '../CallbackView.vue'
import { useAuthStore } from '@/stores/auth'

const Empty = { render: () => null }

async function mountAt(
  path: string,
): Promise<{ router: Router; text: () => string; wrapper: VueWrapper }> {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/callback', name: 'callback', component: CallbackView },
      { path: '/', name: 'home', component: Empty },
      { path: '/gallery/:mediaId', name: 'gallery-media', component: Empty },
    ],
  })
  await router.push(path)
  const wrapper = mount(CallbackView, { global: { plugins: [router, ui] } })
  await flushPromises()
  return { router, text: () => wrapper.text(), wrapper }
}

describe('CallbackView', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
  })

  describe('given the Hosted UI redirected back with code and state', () => {
    describe('when the login completes without a page to reopen', () => {
      it('then both values are passed to the store and the home opens with the gallery', async () => {
        const auth = useAuthStore()
        const handleCallback = vi.spyOn(auth, 'handleCallback').mockResolvedValue(null)
        const startRefresh = vi.spyOn(auth, 'startProactiveRefresh').mockImplementation(() => {})

        const { router } = await mountAt('/callback?code=abc&state=xyz')

        expect(handleCallback).toHaveBeenCalledWith('abc', 'xyz')
        expect(startRefresh).toHaveBeenCalled()
        expect(router.currentRoute.value.fullPath).toBe('/')
      })
    })

    describe('when the login had started from a specific page', () => {
      it('then that page is reopened', async () => {
        const auth = useAuthStore()
        vi.spyOn(auth, 'handleCallback').mockResolvedValue('/gallery/m42')
        vi.spyOn(auth, 'startProactiveRefresh').mockImplementation(() => {})

        const { router } = await mountAt('/callback?code=abc&state=xyz')

        expect(router.currentRoute.value.fullPath).toBe('/gallery/m42')
      })
    })

    describe('when the login fails (e.g. forged state)', () => {
      it('then an error is shown and the page stays', async () => {
        vi.spyOn(useAuthStore(), 'handleCallback').mockRejectedValue(
          new Error('Stato OAuth non valido'),
        )

        const { router, text } = await mountAt('/callback?code=abc&state=forged')

        expect(text()).toContain('Accesso non riuscito')
        expect(router.currentRoute.value.name).toBe('callback')
      })

      it('then the SSO can be started again', async () => {
        const auth = useAuthStore()
        vi.spyOn(auth, 'handleCallback').mockRejectedValue(new Error('Stato OAuth non valido'))
        const login = vi.spyOn(auth, 'login').mockResolvedValue()
        const { wrapper } = await mountAt('/callback?code=abc&state=forged')

        await wrapper.get('[data-test="retry"]').trigger('click')

        expect(login).toHaveBeenCalled()
      })
    })
  })

  describe('given no authorization code', () => {
    it('then the store is not called and the problem is reported', async () => {
      const handleCallback = vi.spyOn(useAuthStore(), 'handleCallback')

      const { text } = await mountAt('/callback?state=xyz')

      expect(handleCallback).not.toHaveBeenCalled()
      expect(text()).toContain('Codice di autorizzazione mancante')
    })

    it('then the SSO can be started again', async () => {
      const login = vi.spyOn(useAuthStore(), 'login').mockResolvedValue()
      const { wrapper } = await mountAt('/callback?error=access_denied')

      await wrapper.get('[data-test="retry"]').trigger('click')

      expect(login).toHaveBeenCalled()
    })
  })
})
