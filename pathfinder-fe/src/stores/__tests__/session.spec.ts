import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'

const json = vi.fn<(path: string, init?: unknown) => Promise<unknown>>()
vi.mock('@/api', () => ({ api: { json: (path: string, init?: unknown) => json(path, init) } }))

const { useSessionStore } = await import('../session')
const { useAuthStore } = await import('../auth')

describe('session store', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    json.mockReset()
    useAuthStore().user = { sub: 'u1', email: 'u1@example.com' }
  })

  describe('given a user with the read permissions', () => {
    beforeEach(() => {
      json.mockResolvedValue({ sub: 'u1', permissions: ['VIEW_MEDIA', 'DOWNLOAD_MEDIA'] })
    })

    describe('when the session is loaded', () => {
      it('then it reads /session and allows only the permissions received', async () => {
        const session = useSessionStore()

        await session.load()

        expect(json).toHaveBeenCalledWith('/session', undefined)
        expect(session.can('VIEW_MEDIA')).toBe(true)
        expect(session.can('DOWNLOAD_MEDIA')).toBe(true)
        expect(session.can('EDIT_MEDIA')).toBe(false)
      })
    })

    describe('when it is loaded twice for the same user', () => {
      it('then the backend is called only once', async () => {
        const session = useSessionStore()

        await session.load()
        await session.load()

        expect(json).toHaveBeenCalledTimes(1)
      })
    })

    describe('when another user logs in', () => {
      it('then the permissions are read again', async () => {
        const session = useSessionStore()
        await session.load()

        useAuthStore().user = { sub: 'u2', email: 'u2@example.com' }
        await session.load()

        expect(json).toHaveBeenCalledTimes(2)
      })
    })

    describe('when the reload is forced', () => {
      it('then the backend is called again', async () => {
        const session = useSessionStore()
        await session.load()

        await session.load({ force: true })

        expect(json).toHaveBeenCalledTimes(2)
      })
    })
  })

  describe('given the backend fails', () => {
    it('then nothing is allowed, the error is kept and the next load retries', async () => {
      json.mockRejectedValueOnce(new Error('boom'))
      const session = useSessionStore()

      await session.load()

      expect(session.can('VIEW_MEDIA')).toBe(false)
      expect(session.error).toBe('boom')

      json.mockResolvedValueOnce({ sub: 'u1', permissions: ['VIEW_MEDIA'] })
      await session.load()

      expect(session.can('VIEW_MEDIA')).toBe(true)
      expect(session.error).toBeNull()
    })
  })
})
