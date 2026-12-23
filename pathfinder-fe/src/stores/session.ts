import { defineStore } from 'pinia'
import { api } from '@/api'
import { useAuthStore } from './auth'

/** Permessi applicativi, come l'enum `Permission` del backend (docs/access-control.md). */
export type Permission =
  'VIEW_MEDIA' | 'DOWNLOAD_MEDIA' | 'EDIT_MEDIA' | 'DELETE_MEDIA' | 'MANAGE_SOCIAL'

/** Risposta di GET /api/session: utente e permessi che derivano dai suoi gruppi Cognito. */
interface SessionDto {
  sub: string
  permissions: Permission[]
}

interface SessionState {
  permissions: Permission[]
  /** `sub` dell'utente a cui si riferiscono i permessi: a un cambio di utente si rileggono. */
  loadedFor: string | null
  error: string | null
}

/**
 * Permessi dell'utente autenticato, letti da `GET /session`. Servono solo a nascondere i comandi non permessi:
 * il controllo vero è nel backend, che risponde 403.
 */
export const useSessionStore = defineStore('session', {
  state: (): SessionState => ({
    permissions: [],
    loadedFor: null,
    error: null,
  }),

  getters: {
    can: (state) => (permission: Permission) => state.permissions.includes(permission),
  },

  actions: {
    /** Legge i permessi una volta per utente; `force` li rilegge comunque. Se la chiamata fallisce non permette nulla. */
    async load(options: { force?: boolean } = {}) {
      const sub = useAuthStore().user?.sub ?? null
      if (
        !options.force &&
        this.error === null &&
        this.loadedFor !== null &&
        this.loadedFor === sub
      )
        return

      try {
        const session = await api.json<SessionDto>('/session')
        this.permissions = session.permissions
        this.loadedFor = sub
        this.error = null
      } catch (e) {
        this.permissions = []
        this.loadedFor = null
        this.error = e instanceof Error ? e.message : String(e)
      }
    },
  },
})
