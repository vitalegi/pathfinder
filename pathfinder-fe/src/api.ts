import { createAuthenticatedApiClient } from '@vitalegi/auth-cognito'
import router from './router'
import { useAuthStore } from './stores/auth'

/**
 * Client del backend: header di autenticazione, un solo refresh per più 401 contemporanei e,
 * a sessione scaduta, pulizia dello store e pagina "session-expired".
 * Il router è passato come funzione per evitare l'import circolare router → store → api → router.
 */
export const api = createAuthenticatedApiClient(useAuthStore, {
  router: () => router,
  baseUrl: '/api',
})
