import { defineAuthStore } from '@vitalegi/auth-cognito'
import { loadAuthConfig } from './authConfig'

/** Dati restituiti da GET /api/auth/me (servizio condiviso `auth`). */
export interface AuthUser {
  sub: string
  email: string
}

const config = await loadAuthConfig({
  fetch: (input, init) => fetch(input, init),
  storage: localStorage,
  env: {
    VITE_COGNITO_DOMAIN: import.meta.env.VITE_COGNITO_DOMAIN,
    VITE_COGNITO_CLIENT_ID: import.meta.env.VITE_COGNITO_CLIENT_ID,
  },
})

/**
 * Autenticazione Cognito (Hosted UI + PKCE) da @vitalegi/auth-cognito: token solo in memoria, sessione ripristinata
 * dal cookie di refresh httpOnly del servizio `auth` (endpoint /api/auth/{config,callback,refresh,logout,me}).
 */
export const useAuthStore = defineAuthStore<AuthUser>({
  ...config,
  redirectUri: import.meta.env.VITE_REDIRECT_URI ?? `${window.location.origin}/callback`,
  storageKeyPrefix: 'pathfinder',
})
