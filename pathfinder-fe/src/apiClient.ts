import { useAuthStore } from './stores/auth'
import router from './router'

interface RequestOptions extends RequestInit {
  skipAuth?: boolean
}

async function goToSessionExpired() {
  const auth = useAuthStore()
  auth.expireSession()
  await router.push({ name: 'session-expired' })
}

export async function apiFetch(url: string, options: RequestOptions = {}): Promise<Response> {
  const auth = useAuthStore()

  const doFetch = () => {
    const headers = new Headers(options.headers)
    if (!options.skipAuth && auth.accessToken) {
      headers.set('Authorization', `Bearer ${auth.accessToken}`)
    }
    return fetch(url, { ...options, headers, credentials: 'include' })
  }

  let response = await doFetch()

  if (response.status === 401 && !options.skipAuth) {
    const refreshed = await auth.refresh() // coalescing già gestito nello store

    if (!refreshed) {
      await goToSessionExpired()
      throw new Error('Sessione scaduta')
    }

    response = await doFetch() // retry con nuovo access_token

    if (response.status === 401) {
      // Il refresh è andato a buon fine ma l'API rifiuta comunque
      // (es. utente disabilitato, permessi revocati): sessione scaduta
      await goToSessionExpired()
      throw new Error('Sessione non valida')
    }
  }

  return response
}

export async function apiFetchJson<T>(url: string, options: RequestOptions = {}): Promise<T> {
  const response = await apiFetch(url, options)
  if (!response.ok) {
    throw new Error(`Errore API: ${response.status}`)
  }
  return response.json() as Promise<T>
}
