import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import router from '@/router'
import { useAuthStore } from '@/stores/auth'

describe('router', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
  })

  describe('given no session', () => {
    describe('when a media of the gallery is opened from a link', () => {
      it('then the home opens with the page to reopen after the login', async () => {
        vi.spyOn(useAuthStore(), 'refresh').mockResolvedValue(false)

        await router.push('/gallery/m42?sort=asc')

        expect(router.currentRoute.value.name).toBe('home')
        expect(router.currentRoute.value.query.redirect).toBe('/gallery/m42?sort=asc')
      })
    })
  })

  describe('given the gallery and its viewer', () => {
    it('then they share the view instance, so grid and scroll survive opening a media', () => {
      const home = router.resolve('/')
      const media = router.resolve('/gallery/m42')

      expect(media.name).toBe('gallery-media')
      expect(media.params.mediaId).toBe('m42')
      expect(media.meta.viewKey).toBeDefined()
      expect(media.meta.viewKey).toBe(home.meta.viewKey)
    })
  })

  describe('given the old pages', () => {
    it('then /gallery without a media, /about and /session-expired no longer exist, and /media stays to the media server', () => {
      const paths = ['/gallery', '/about', '/session-expired', '/media/m42']

      expect(paths.filter((path) => router.resolve(path).matched.length > 0)).toEqual([])
    })
  })
})
