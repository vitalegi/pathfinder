import { setActivePinia, createPinia } from 'pinia'
import { describe, it, expect, vi, beforeEach } from 'vitest'
import { useAuthStore } from '../auth'

/** Risposta parziale di fetch: i test leggono solo alcuni campi. */
const fakeResponse = (init: Partial<Response>) => init as Response

describe('useAuthStore', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    sessionStorage.clear()
    vi.restoreAllMocks()
  })

  describe('login / loginWithProvider', () => {
    beforeEach(() => {
      vi.stubGlobal('location', {
        href: '',
      })
    })

    it('login genera un code_verifier e reindirizza a Hosted UI con code_challenge S256', async () => {
      const auth = useAuthStore()
      await auth.login()

      expect(sessionStorage.getItem('pkce_verifier')).toBeTruthy()
      expect(window.location.href).toContain('response_type=code')
      expect(window.location.href).toContain('code_challenge_method=S256')
      expect(window.location.href).not.toContain('identity_provider')
    })

    it('loginWithProvider aggiunge identity_provider ai parametri', async () => {
      const auth = useAuthStore()
      await auth.loginWithProvider('Google')

      expect(window.location.href).toContain('identity_provider=Google')
    })
  })

  describe('handleCallback', () => {
    it('fallisce se manca il verifier in sessionStorage', async () => {
      const auth = useAuthStore()
      await expect(auth.handleCallback('some-code')).rejects.toThrow('PKCE verifier mancante')
    })

    it('fallisce se il backend risponde con errore', async () => {
      sessionStorage.setItem('pkce_verifier', 'verifier-123')
      global.fetch = vi.fn<typeof fetch>().mockResolvedValue(fakeResponse({ ok: false }))

      const auth = useAuthStore()
      await expect(auth.handleCallback('code')).rejects.toThrow('Callback fallito')
    })

    it('chiama il backend con code e verifier, salva i token e recupera lo user', async () => {
      sessionStorage.setItem('pkce_verifier', 'verifier-123')

      global.fetch = vi
        .fn<typeof fetch>()
        .mockResolvedValueOnce(
          fakeResponse({
            ok: true,
            json: async () => ({ access_token: 'at', id_token: 'it' }),
          }),
        )
        .mockResolvedValueOnce(
          fakeResponse({
            ok: true,
            json: async () => ({ sub: 'user-1', email: 'a@b.com' }),
          }),
        )

      const auth = useAuthStore()
      await auth.handleCallback('auth-code')

      expect(fetch).toHaveBeenNthCalledWith(
        1,
        '/api/auth/callback',
        expect.objectContaining({
          method: 'POST',
          credentials: 'include',
          body: JSON.stringify({ code: 'auth-code', codeVerifier: 'verifier-123' }),
        }),
      )
      expect(auth.accessToken).toBe('at')
      expect(auth.idToken).toBe('it')
      expect(auth.user?.email).toBe('a@b.com')
      expect(auth.isAuthenticated).toBe(true)
      expect(sessionStorage.getItem('pkce_verifier')).toBeNull()
    })
  })

  describe('refresh', () => {
    it('su risposta ok aggiorna i token e ritorna true', async () => {
      global.fetch = vi.fn<typeof fetch>().mockResolvedValue(
        fakeResponse({
          ok: true,
          json: async () => ({ access_token: 'new-at', id_token: 'new-it' }),
        }),
      )

      const auth = useAuthStore()
      const result = await auth.refresh()

      expect(result).toBe(true)
      expect(auth.accessToken).toBe('new-at')
    })

    it('su risposta non ok ritorna false senza toccare lo stato locale', async () => {
      global.fetch = vi.fn<typeof fetch>().mockResolvedValue(fakeResponse({ ok: false }))

      const auth = useAuthStore()
      const result = await auth.refresh()

      expect(result).toBe(false)
      expect(auth.accessToken).toBeNull()
    })

    it('chiamate in parallelo: un solo fetch verso /api/auth/refresh (coalescing)', async () => {
      global.fetch = vi.fn<typeof fetch>().mockResolvedValue(
        fakeResponse({
          ok: true,
          json: async () => ({ access_token: 'new-at', id_token: 'new-it' }),
        }),
      )

      const auth = useAuthStore()
      await Promise.all([auth.refresh(), auth.refresh(), auth.refresh()])

      expect(fetch).toHaveBeenCalledTimes(1)
    })
  })

  describe('logout', () => {
    it('resetta lo stato locale e naviga verso /api/auth/logout', () => {
      vi.stubGlobal('location', {
        href: '',
      })

      const auth = useAuthStore()
      auth.accessToken = 'at'
      auth.idToken = 'it'
      auth.user = { sub: 'u1', email: 'a@b.com' }

      auth.logout()

      expect(auth.accessToken).toBeNull()
      expect(auth.idToken).toBeNull()
      expect(auth.user).toBeNull()
      expect(window.location.href).toBe('/api/auth/logout')
    })
  })

  describe('refresh proattivo', () => {
    it('startProactiveRefresh pianifica un interval, stopProactiveRefresh lo cancella', () => {
      vi.useFakeTimers()
      const setIntervalSpy = vi.spyOn(window, 'setInterval')
      const clearIntervalSpy = vi.spyOn(window, 'clearInterval')

      const auth = useAuthStore()
      auth.startProactiveRefresh()

      expect(setIntervalSpy).toHaveBeenCalledWith(expect.any(Function), 5 * 60 * 1000)

      auth.stopProactiveRefresh()
      expect(clearIntervalSpy).toHaveBeenCalled()

      vi.useRealTimers()
    })
  })
})
