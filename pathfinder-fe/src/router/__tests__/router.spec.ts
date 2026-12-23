import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import router from '@/router'
import { useAuthStore } from '@/stores/auth'
import { useSessionStore } from '@/stores/session'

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

  describe('given a session', () => {
    async function loginWith(permissions: string[]) {
      const auth = useAuthStore()
      vi.spyOn(auth, 'refresh').mockResolvedValue(true)
      auth.accessToken = 'token'
      auth.user = { sub: 'u1', email: 'u1@example.com' }
      const session = useSessionStore()
      vi.spyOn(session, 'load').mockImplementation(async () => {
        session.permissions = permissions as never
      })
      await router.push('/callback')
    }

    describe('when a link to the old "Pics of the day" section is opened', () => {
      it('then "Pic of the day" opens on the same media', async () => {
        await loginWith(['VIEW_MEDIA'])

        await router.push('/pics-of-the-day/m42')

        expect(router.currentRoute.value.name).toBe('pic-of-the-day')
        expect(router.currentRoute.value.params.mediaId).toBe('m42')
      })
    })

    describe('when a reader opens "Mi sento fortunato" on a media', () => {
      it('then the lucky section opens on that media', async () => {
        await loginWith(['VIEW_MEDIA'])

        await router.push('/lucky/m42')

        expect(router.currentRoute.value.name).toBe('lucky')
        expect(router.currentRoute.value.params.mediaId).toBe('m42')
      })
    })

    describe('when the user cannot see the media', () => {
      it('then the gallery and the sections open the no-access page', async () => {
        await loginWith([])

        const reached: unknown[] = []
        for (const path of ['/', '/gallery/m42', '/pic-of-the-day', '/on-this-day']) {
          await router.push(path)
          reached.push(router.currentRoute.value.name)
        }

        expect(reached).toEqual(['no-access', 'no-access', 'no-access', 'no-access'])
      })
    })

    describe('when a reader opens the trash', () => {
      it('then the gallery opens instead', async () => {
        await loginWith(['VIEW_MEDIA', 'DOWNLOAD_MEDIA'])

        await router.push('/trash')

        expect(router.currentRoute.value.name).toBe('home')
      })
    })

    describe('when an admin opens the trash', () => {
      it('then the trash opens', async () => {
        await loginWith(['VIEW_MEDIA', 'DELETE_MEDIA'])

        await router.push('/trash')

        expect(router.currentRoute.value.name).toBe('trash')
      })
    })

    describe('when the user can see the media', () => {
      it('then the gallery opens', async () => {
        await loginWith(['VIEW_MEDIA'])

        await router.push('/pic-of-the-day')

        expect(router.currentRoute.value.name).toBe('pic-of-the-day')
      })
    })
  })

  describe('given no session on the no-access page', () => {
    it('then the landing opens', async () => {
      vi.spyOn(useAuthStore(), 'refresh').mockResolvedValue(false)

      await router.push('/no-access')

      expect(router.currentRoute.value.name).toBe('home')
    })
  })
})
