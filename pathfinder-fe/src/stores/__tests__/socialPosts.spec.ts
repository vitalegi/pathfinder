import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import type { SocialPostSummaryDto } from '@/types/media'

const json = vi.fn<(path: string, init?: unknown) => Promise<unknown>>()
vi.mock('@/api', () => ({ api: { json: (path: string, init?: unknown) => json(path, init) } }))

const { useSocialPostsStore } = await import('../socialPosts')

describe('useSocialPostsStore', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    json.mockReset()
  })

  describe('given the "Post" tab', () => {
    it('then it reads the posts', async () => {
      json.mockResolvedValue([{ postId: 'p1' } as SocialPostSummaryDto])
      const store = useSocialPostsStore()

      await store.load()

      expect(json).toHaveBeenCalledWith('/social/posts', undefined)
      expect(store.posts.map((p) => p.postId)).toEqual(['p1'])
      expect(store.loading).toBe(false)
    })
  })

  describe('given the request fails', () => {
    it('then it reports the error and shows no post', async () => {
      json.mockRejectedValue(new Error('boom'))
      const store = useSocialPostsStore()

      await store.load()

      expect(store.error).toBe('Impossibile caricare i post')
      expect(store.posts).toEqual([])
    })
  })
})
