import { defineAuthStore } from '@vitalegi/auth-cognito'

/** Dati restituiti da GET /api/auth/me. */
export interface AuthUser {
  sub: string
  email: string
}

/**
 * Autenticazione Cognito (Hosted UI + PKCE) da @vitalegi/auth-cognito.
 * Endpoint di default: /api/auth/{callback,refresh,logout,me}.
 */
export const useAuthStore = defineAuthStore<AuthUser>({
  cognitoDomain: import.meta.env.VITE_COGNITO_DOMAIN,
  clientId: import.meta.env.VITE_COGNITO_CLIENT_ID,
  redirectUri: import.meta.env.VITE_REDIRECT_URI ?? `${window.location.origin}/callback`,
  storageKeyPrefix: 'pathfinder',
})
