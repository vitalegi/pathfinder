import { setActivePinia, createPinia } from 'pinia'
import { describe, it, expect, vi, beforeEach } from 'vitest'
import { apiFetch, apiFetchJson } from '../apiClient'
import { useAuthStore } from '../stores/auth'

/** Risposta parziale di fetch: i test leggono solo alcuni campi. */
const fakeResponse = (init: Partial<Response>) => init as Response

describe('apiFetch', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    vi.restoreAllMocks()
  })

  it("su 200 non tenta refresh e passa l'access token", async () => {
    const auth = useAuthStore()
    auth.accessToken = 'valid-token'

    global.fetch = vi.fn<typeof fetch>().mockResolvedValue(fakeResponse({ status: 200, ok: true }))

    const response = await apiFetch('/api/media')

    expect(response.status).toBe(200)
    expect(fetch).toHaveBeenCalledTimes(1)
    const [, options] = (fetch as ReturnType<typeof vi.fn>).mock.calls[0] || []
    expect((options.headers as Headers).get('Authorization')).toBe('Bearer valid-token')
  })

  it('su 401 tenta il refresh e ritenta la richiesta', async () => {
    const auth = useAuthStore()
    auth.accessToken = 'expired-token'

    global.fetch = vi
      .fn<typeof fetch>()
      .mockResolvedValueOnce(fakeResponse({ status: 401 }))
      .mockResolvedValueOnce(fakeResponse({ status: 200, ok: true }))

    vi.spyOn(auth, 'refresh').mockImplementation(async () => {
      auth.accessToken = 'refreshed-token'
      return true
    })

    const response = await apiFetch('/api/media')

    expect(fetch).toHaveBeenCalledTimes(2)
    expect(response.status).toBe(200)
  })

  it('su 401 con refresh fallito, marca la sessione scaduta e propaga errore', async () => {
    const auth = useAuthStore()
    auth.accessToken = 'expired-token'

    global.fetch = vi.fn<typeof fetch>().mockResolvedValueOnce(fakeResponse({ status: 401 }))
    vi.spyOn(auth, 'refresh').mockResolvedValue(false)
    const expireSpy = vi.spyOn(auth, 'expireSession')

    await expect(apiFetch('/api/media')).rejects.toThrow('Sessione scaduta')
    expect(expireSpy).toHaveBeenCalled()
    expect(fetch).toHaveBeenCalledTimes(1) // nessun retry se il refresh fallisce
  })

  it('su doppio 401 (retry fallisce ancora) marca la sessione scaduta e propaga errore', async () => {
    const auth = useAuthStore()
    auth.accessToken = 'expired-token'

    global.fetch = vi
      .fn<typeof fetch>()
      .mockResolvedValueOnce(fakeResponse({ status: 401 }))
      .mockResolvedValueOnce(fakeResponse({ status: 401 }))

    vi.spyOn(auth, 'refresh').mockResolvedValue(true)
    const expireSpy = vi.spyOn(auth, 'expireSession')

    await expect(apiFetch('/api/media')).rejects.toThrow('Sessione non valida')
    expect(expireSpy).toHaveBeenCalled()
    expect(fetch).toHaveBeenCalledTimes(2)
  })

  it("skipAuth evita sia il refresh su 401 sia l'header Authorization", async () => {
    const auth = useAuthStore()
    auth.accessToken = 'some-token'

    global.fetch = vi.fn<typeof fetch>().mockResolvedValue(fakeResponse({ status: 401 }))
    const refreshSpy = vi.spyOn(auth, 'refresh')

    const response = await apiFetch('/api/public', { skipAuth: true })

    expect(response.status).toBe(401)
    expect(refreshSpy).not.toHaveBeenCalled()
    const [, options] = (fetch as ReturnType<typeof vi.fn>).mock.calls[0] || []
    expect((options.headers as Headers).has('Authorization')).toBe(false)
  })
})

describe('apiFetchJson', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    vi.restoreAllMocks()
  })

  it('ritorna il body parsato su risposta ok', async () => {
    global.fetch = vi.fn<typeof fetch>().mockResolvedValue(
      fakeResponse({
        status: 200,
        ok: true,
        json: async () => ({ hello: 'world' }),
      }),
    )

    const data = await apiFetchJson<{ hello: string }>('/api/media')
    expect(data).toEqual({ hello: 'world' })
  })

  it('lancia un errore su risposta non ok', async () => {
    global.fetch = vi.fn<typeof fetch>().mockResolvedValue(fakeResponse({ status: 500, ok: false }))

    await expect(apiFetchJson('/api/media')).rejects.toThrow('Errore API: 500')
  })
})
