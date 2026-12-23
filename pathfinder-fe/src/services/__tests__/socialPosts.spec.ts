import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import type { MediaSummaryDto, SocialPostDto } from '@/types/media'

const json = vi.fn<(path: string, init?: { method?: string; body?: unknown }) => Promise<unknown>>()
vi.mock('@/api', () => ({
  api: { json: (path: string, init?: { method?: string; body?: unknown }) => json(path, init) },
}))

const { addToPost, createPost, deletePost, updatePost } = await import('../socialPosts')
const { useMediaStore } = await import('@/stores/media')
const { useSocialStore } = await import('@/stores/social')
const { useSocialPostsStore } = await import('@/stores/socialPosts')

const ref = { postId: 'p1', title: 'Estate', status: 'DRAFT' as const, publishDate: null }

function media(mediaId: string, posts: MediaSummaryDto['posts'] = []): MediaSummaryDto {
  return { mediaId, posts } as MediaSummaryDto
}

function post(items: MediaSummaryDto[]): SocialPostDto {
  return {
    postId: 'p1',
    title: 'Estate',
    caption: '',
    publishDate: null,
    status: 'DRAFT',
    tags: [],
    media: items,
  }
}

const postsOf = (mediaId: string) =>
  useMediaStore()
    .items.find((m) => m.mediaId === mediaId)!
    .posts.map((p) => p.postId)

describe('socialPosts service', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    json.mockReset()
    useMediaStore().items = [media('a'), media('b')]
    useSocialStore().items = [media('a')]
    useSocialPostsStore().loaded = true
  })

  describe('given selected media', () => {
    describe('when a post is created', () => {
      it('then the backend creates it and the media show the new post', async () => {
        json.mockResolvedValue(post([media('a', [ref])]))

        const created = await createPost(['a'])

        expect(json).toHaveBeenCalledWith('/social/posts', {
          method: 'POST',
          body: { mediaIds: ['a'] },
        })
        expect(created.postId).toBe('p1')
        expect(postsOf('a')).toEqual(['p1'])
        expect(useSocialStore().items[0]!.posts).toEqual([ref])
        expect(useSocialPostsStore().loaded).toBe(false)
      })
    })

    describe('when they are added to a post', () => {
      it('then the backend appends them', async () => {
        json.mockResolvedValue(post([media('a', [ref]), media('b', [ref])]))

        await addToPost('p1', ['b'])

        expect(json).toHaveBeenCalledWith('/social/posts/p1/media', {
          method: 'POST',
          body: ['b'],
        })
        expect(postsOf('b')).toEqual(['p1'])
      })
    })
  })

  describe('given a post with two media', () => {
    beforeEach(() => {
      useMediaStore().items = [media('a', [ref]), media('b', [ref])]
    })

    describe('when one media is taken out of the post', () => {
      it('then that media no longer shows the post', async () => {
        json.mockResolvedValue(post([media('a', [ref])]))
        const request = {
          title: 'Estate',
          caption: '',
          publishDate: null,
          status: 'DRAFT' as const,
          tags: [],
          mediaIds: ['a'],
        }

        await updatePost('p1', request)

        expect(json).toHaveBeenCalledWith('/social/posts/p1', { method: 'PUT', body: request })
        expect(postsOf('a')).toEqual(['p1'])
        expect(postsOf('b')).toEqual([])
      })
    })

    describe('when the post is deleted', () => {
      it('then no media shows it any more', async () => {
        json.mockResolvedValue(undefined)

        await deletePost('p1')

        expect(json).toHaveBeenCalledWith('/social/posts/p1', { method: 'DELETE' })
        expect(postsOf('a')).toEqual([])
        expect(postsOf('b')).toEqual([])
        expect(useSocialPostsStore().loaded).toBe(false)
      })
    })
  })
})
