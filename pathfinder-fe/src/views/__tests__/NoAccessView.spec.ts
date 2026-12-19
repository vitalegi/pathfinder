import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'
import ui from '@nuxt/ui/vue-plugin'
import NoAccessView from '../NoAccessView.vue'
import { useAuthStore } from '@/stores/auth'
import { useSessionStore } from '@/stores/session'

async function mountView() {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', name: 'home', component: { template: '<div />' } },
      { path: '/no-access', name: 'no-access', component: NoAccessView },
    ],
  })
  await router.push('/no-access')
  const wrapper = mount(NoAccessView, { global: { plugins: [router, ui] } })
  return { wrapper, router }
}

describe('NoAccessView', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    useAuthStore().user = { sub: 'u1', email: 'u1@example.com' }
  })

  describe('given a user without access', () => {
    it('then it explains it and shows who is logged in', async () => {
      const { wrapper } = await mountView()

      expect(wrapper.text()).toContain('u1@example.com')
      expect(wrapper.text()).toContain('Non hai accesso')
    })

    describe('when logout is clicked', () => {
      it('then the session ends', async () => {
        const logout = vi.spyOn(useAuthStore(), 'logout').mockImplementation(() => {})
        const { wrapper } = await mountView()

        await wrapper.find('[data-test="logout"]').trigger('click')

        expect(logout).toHaveBeenCalledTimes(1)
      })
    })

    describe('when retry is clicked and the access has been granted', () => {
      it('then the token and the permissions are read again and the gallery opens', async () => {
        const refresh = vi.spyOn(useAuthStore(), 'refresh').mockResolvedValue(true)
        const session = useSessionStore()
        const load = vi.spyOn(session, 'load').mockImplementation(async () => {
          session.permissions = ['VIEW_MEDIA']
        })
        const { wrapper, router } = await mountView()

        await wrapper.find('[data-test="retry"]').trigger('click')
        await flushPromises()

        expect(refresh).toHaveBeenCalledTimes(1)
        expect(load).toHaveBeenCalledWith({ force: true })
        expect(router.currentRoute.value.name).toBe('home')
      })
    })
  })
})
