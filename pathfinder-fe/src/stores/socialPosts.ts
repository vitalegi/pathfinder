import { defineStore } from 'pinia'
import { api } from '@/api'
import type { SocialPostSummaryDto } from '@/types/media'

interface SocialPostsState {
  posts: SocialPostSummaryDto[]
  loading: boolean
  error: string | null
  /** false dopo una modifica a un post: l'elenco va riletto alla prossima apertura */
  loaded: boolean
}

/** Sezione "Social", scheda "Post": tutti i post, dall'ultimo modificato. */
export const useSocialPostsStore = defineStore('socialPosts', {
  state: (): SocialPostsState => ({ posts: [], loading: false, error: null, loaded: false }),

  actions: {
    async load() {
      this.loading = true
      this.error = null
      try {
        this.posts = await api.json<SocialPostSummaryDto[]>('/social/posts')
        this.loaded = true
      } catch {
        this.posts = []
        this.error = 'Impossibile caricare i post'
      } finally {
        this.loading = false
      }
    },
  },
})
