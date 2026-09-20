import { defineStore } from 'pinia'
import { apiFetchJson } from '@/apiClient'
import type { TagNamespaceDto } from '@/types/tags'

interface TagsState {
  namespaces: TagNamespaceDto[]
  loading: boolean
  loaded: boolean
  error: string | null
}

export const useTagsStore = defineStore('tags', {
  state: (): TagsState => ({
    namespaces: [],
    loading: false,
    loaded: false,
    error: null,
  }),

  actions: {
    /** Carica l'albero tag una sola volta per sessione; force=true per ricaricare. */
    async fetchTags(force = false) {
      if (this.loaded && !force) return
      if (this.loading) return

      this.loading = true
      this.error = null

      try {
        this.namespaces = await apiFetchJson<TagNamespaceDto[]>('/api/tags')
        this.loaded = true
      } catch {
        this.error = 'Impossibile caricare i tag'
      } finally {
        this.loading = false
      }
    },
  },
})
