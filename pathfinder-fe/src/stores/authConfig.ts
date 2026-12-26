/** Configurazione pubblica del client Cognito, da GET /api/auth/config del servizio condiviso `auth`. */
interface RemoteConfig {
  client_id: string
  authorize_url: string
}

export interface AuthConfig {
  cognitoDomain: string
  clientId: string
}

interface Deps {
  fetch: typeof fetch
  storage: Pick<Storage, 'getItem' | 'setItem'>
  env: { VITE_COGNITO_DOMAIN?: string; VITE_COGNITO_CLIENT_ID?: string }
}

const CONFIG_KEY = 'pathfinder.auth-config'
const AUTHORIZE_SUFFIX = '/oauth2/authorize'

/**
 * Dominio e client id di Cognito non stanno nell'immagine: si leggono all'avvio dal servizio `auth` e si tengono in
 * localStorage per avviare l'app anche senza rete. In sviluppo valgono le variabili VITE_* (vedi .env.development.local.example).
 */
export async function loadAuthConfig(deps: Deps): Promise<AuthConfig> {
  const fromEnv: AuthConfig = {
    cognitoDomain: deps.env.VITE_COGNITO_DOMAIN ?? '',
    clientId: deps.env.VITE_COGNITO_CLIENT_ID ?? '',
  }
  if (fromEnv.cognitoDomain && fromEnv.clientId) return fromEnv
  try {
    const response = await deps.fetch('/api/auth/config')
    if (response.ok) {
      const body = (await response.json()) as RemoteConfig
      const config: AuthConfig = {
        cognitoDomain: body.authorize_url.replace(AUTHORIZE_SUFFIX, ''),
        clientId: body.client_id,
      }
      deps.storage.setItem(CONFIG_KEY, JSON.stringify(config))
      return config
    }
  } catch {
    // senza rete si usa l'ultima configurazione salvata
  }
  try {
    const cached = deps.storage.getItem(CONFIG_KEY)
    if (cached) return JSON.parse(cached) as AuthConfig
  } catch {
    // configurazione salvata illeggibile: si ignora
  }
  return fromEnv
}
