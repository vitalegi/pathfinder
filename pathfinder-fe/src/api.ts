import { createAuthenticatedApiClient } from '@vitalegi/auth-cognito'
import router from './router'
import { useAuthStore } from './stores/auth'

/**
 * Client del backend: header di autenticazione, un solo refresh per più 401 contemporanei e,
 * a sessione scaduta, pulizia dello store e ritorno alla landing con l'avviso (home con ?expired=1).
 * Il router è passato come funzione per evitare l'import circolare router → store → api → router.
 */
export const api = createAuthenticatedApiClient(useAuthStore, {
  router: () => router,
  baseUrl: '/api',
  sessionExpiredRoute: { name: 'home', query: { expired: '1' } },
})
