import { beforeEach, describe, expect, it, vi } from 'vitest'
import { loadAuthConfig } from '../authConfig'

const REMOTE = {
  client_id: 'client-1',
  authorize_url: 'https://login.example.test/oauth2/authorize',
}

function jsonResponse(body: unknown, ok = true): Response {
  return { ok, json: () => Promise.resolve(body) } as Response
}

describe('loadAuthConfig', () => {
  beforeEach(() => {
    localStorage.clear()
  })

  describe('given the auth service answers', () => {
    describe('when the config is loaded', () => {
      it('then it derives the Cognito domain and client id and caches them', async () => {
        // given
        const fetchMock = vi.fn<typeof fetch>().mockResolvedValue(jsonResponse(REMOTE))
        // when
        const config = await loadAuthConfig({ fetch: fetchMock, storage: localStorage, env: {} })
        // then
        expect(config).toEqual({
          cognitoDomain: 'https://login.example.test',
          clientId: 'client-1',
        })
        expect(fetchMock).toHaveBeenCalledWith('/api/auth/config')
        expect(JSON.parse(localStorage.getItem('pathfinder.auth-config') ?? 'null')).toEqual(config)
      })
    })
  })

  describe('given the auth service is unreachable and a config was cached', () => {
    describe('when the config is loaded', () => {
      it('then it returns the cached config', async () => {
        // given
        const cached = { cognitoDomain: 'https://cached.example.test', clientId: 'cached' }
        localStorage.setItem('pathfinder.auth-config', JSON.stringify(cached))
        const fetchMock = vi.fn<typeof fetch>().mockRejectedValue(new TypeError('offline'))
        // when
        const config = await loadAuthConfig({ fetch: fetchMock, storage: localStorage, env: {} })
        // then
        expect(config).toEqual(cached)
      })
    })
  })

  describe('given the auth service answers with an error and nothing is cached', () => {
    describe('when the config is loaded', () => {
      it('then it returns an empty config', async () => {
        // given
        const fetchMock = vi.fn<typeof fetch>().mockResolvedValue(jsonResponse({}, false))
        // when
        const config = await loadAuthConfig({ fetch: fetchMock, storage: localStorage, env: {} })
        // then
        expect(config).toEqual({ cognitoDomain: '', clientId: '' })
      })
    })
  })

  describe('given the environment variables are set', () => {
    describe('when the config is loaded', () => {
      it('then it uses them without calling the auth service', async () => {
        // given
        const fetchMock = vi.fn<typeof fetch>()
        const env = {
          VITE_COGNITO_DOMAIN: 'https://dev.example.test',
          VITE_COGNITO_CLIENT_ID: 'dev',
        }
        // when
        const config = await loadAuthConfig({ fetch: fetchMock, storage: localStorage, env })
        // then
        expect(config).toEqual({ cognitoDomain: 'https://dev.example.test', clientId: 'dev' })
        expect(fetchMock).not.toHaveBeenCalled()
      })
    })
  })
})
