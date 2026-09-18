import { defineStore } from 'pinia'

const COGNITO_DOMAIN = import.meta.env.VITE_COGNITO_DOMAIN
const CLIENT_ID = import.meta.env.VITE_COGNITO_CLIENT_ID
const REDIRECT_URI = import.meta.env.VITE_REDIRECT_URI

interface AuthUser {
  sub: string
  email: string
}

interface AuthState {
  accessToken: string | null
  idToken: string | null
  user: AuthUser | null
  refreshPromise: Promise<boolean> | null
  refreshIntervalId: ReturnType<typeof setInterval> | null
}

export const useAuthStore = defineStore('auth', {
  state: (): AuthState => ({
    accessToken: null,
    idToken: null,
    user: null,
    refreshPromise: null,
    refreshIntervalId: null,
  }),

  getters: {
    isAuthenticated: (state) => !!state.accessToken,
  },

  actions: {
    // --- PKCE helpers ---

    _base64UrlEncode(buffer: ArrayBuffer): string {
      const bytes = new Uint8Array(buffer)
      let str = ''
      for (const b of bytes) str += String.fromCharCode(b)
      return btoa(str).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '')
    },

    _generateCodeVerifier(): string {
      const array = new Uint8Array(32)
      crypto.getRandomValues(array)
      return this._base64UrlEncode(array.buffer)
    },

    async _generateCodeChallenge(verifier: string): Promise<string> {
      const encoder = new TextEncoder()
      const digest = await crypto.subtle.digest('SHA-256', encoder.encode(verifier))
      return this._base64UrlEncode(digest)
    },

    async _redirectToHostedUi(extraParams: Record<string, string> = {}) {
      const verifier = this._generateCodeVerifier()
      const challenge = await this._generateCodeChallenge(verifier)
      sessionStorage.setItem('pkce_verifier', verifier)

      const params = new URLSearchParams({
        response_type: 'code',
        client_id: CLIENT_ID,
        redirect_uri: REDIRECT_URI,
        scope: 'openid email',
        code_challenge: challenge,
        code_challenge_method: 'S256',
        ...extraParams,
      })

      window.location.href = `${COGNITO_DOMAIN}/oauth2/authorize?${params}`
    },

    // --- Login ---

    async login() {
      await this._redirectToHostedUi()
    },

    async loginWithProvider(provider: 'Google' | 'SignInWithApple' | 'Facebook') {
      await this._redirectToHostedUi({ identity_provider: provider })
    },

    // --- Callback ---

    async handleCallback(code: string) {
      const verifier = sessionStorage.getItem('pkce_verifier')
      if (!verifier) throw new Error('PKCE verifier mancante')

      const response = await fetch('/api/auth/callback', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        credentials: 'include',
        body: JSON.stringify({ code, codeVerifier: verifier }),
      })

      if (!response.ok) throw new Error('Callback fallito')

      const data = await response.json()
      this.accessToken = data.access_token
      this.idToken = data.id_token
      sessionStorage.removeItem('pkce_verifier')

      await this.fetchMe()
    },

    // --- Refresh (con coalescing) ---

    async refresh(): Promise<boolean> {
      if (this.refreshPromise) return this.refreshPromise

      this.refreshPromise = (async () => {
        const response = await fetch('/api/auth/refresh', {
          method: 'POST',
          credentials: 'include',
        })

        if (!response.ok) {
          return false
        }

        const data = await response.json()
        this.accessToken = data.access_token
        this.idToken = data.id_token
        return true
      })()

      try {
        return await this.refreshPromise
      } finally {
        this.refreshPromise = null
      }
    },

    // --- Refresh proattivo ---

    startProactiveRefresh() {
      this.stopProactiveRefresh()
      this.refreshIntervalId = setInterval(
        () => {
          if (this.isAuthenticated) {
            void this.refresh()
          }
        },
        5 * 60 * 1000,
      )
    },

    stopProactiveRefresh() {
      if (this.refreshIntervalId) {
        clearInterval(this.refreshIntervalId)
        this.refreshIntervalId = null
      }
    },

    // --- Logout esplicito (bottone "Esci"): invalida anche Cognito ---

    logout() {
      this.accessToken = null
      this.idToken = null
      this.user = null
      this.stopProactiveRefresh()
      // Navigazione reale del browser (non fetch): serve per seguire
      // la catena di redirect backend -> Cognito -> frontend
      window.location.href = '/api/auth/logout'
    },

    // --- Sessione scaduta (refresh fallito): pulizia locale SENZA
    // toccare la sessione Hosted UI su Cognito. La navigazione verso la
    // pagina interna di sessione scaduta è responsabilità del chiamante
    // (apiClient), non dello store.
    expireSession() {
      this.accessToken = null
      this.idToken = null
      this.user = null
      this.stopProactiveRefresh()
    },

    // --- /auth/me ---

    async fetchMe() {
      const response = await fetch('/api/auth/me', {
        headers: { Authorization: `Bearer ${this.accessToken}` },
      })
      if (response.ok) {
        this.user = await response.json()
      }
    },
  },
})
