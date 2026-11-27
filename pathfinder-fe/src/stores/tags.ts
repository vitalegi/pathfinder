import { defineStore } from 'pinia'
import { apiFetchJson } from '@/apiClient'
import type { TagNamespaceDto, TagSource } from '@/types/tags'

export interface TagInfo {
  namespace: string
  name: string
  source: TagSource
}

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

  getters: {
    /** tagId → namespace/name/source, per risolvere i tag compatti dei media. */
    tagIndex(state): Map<string, TagInfo> {
      const index = new Map<string, TagInfo>()
      for (const ns of state.namespaces) {
        for (const tag of ns.tags) {
          index.set(tag.tagId, { namespace: ns.namespace, name: tag.name, source: tag.source })
        }
      }
      return index
    },
  },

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
