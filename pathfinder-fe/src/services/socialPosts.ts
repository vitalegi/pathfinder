import { api } from '@/api'
import { useMediaStore } from '@/stores/media'
import { useOnThisDayStore } from '@/stores/onThisDay'
import { usePicOfTheDayStore } from '@/stores/picOfTheDay'
import { useLuckyStore } from '@/stores/lucky'
import { useSocialStore } from '@/stores/social'
import { useSocialPostsStore } from '@/stores/socialPosts'
import type { MediaSummaryDto, SocialPostDto, UpdateSocialPostRequest } from '@/types/media'

function sections() {
  return [
    useMediaStore(),
    useOnThisDayStore(),
    usePicOfTheDayStore(),
    useLuckyStore(),
    useSocialStore(),
  ]
}

/**
 * Allinea i post mostrati dai media delle sezioni caricate: i media del post arrivano aggiornati dal backend, gli
 * altri perdono il post (tolti dal post, o post eliminato).
 */
function syncSections(postId: string, postMedia: MediaSummaryDto[]) {
  const updated = new Map(postMedia.map((m) => [m.mediaId, m]))
  for (const store of sections()) {
    store.items = store.items.map(
      (m) =>
        updated.get(m.mediaId) ?? {
          ...m,
          posts: (m.posts ?? []).filter((p) => p.postId !== postId),
        },
    )
  }
  useSocialPostsStore().loaded = false
}

/** Nuovo post in bozza con i media indicati (titolo e tag dai media, li sceglie il backend). */
export async function createPost(mediaIds: string[]): Promise<SocialPostDto> {
  const post = await api.json<SocialPostDto>('/social/posts', {
    method: 'POST',
    body: { mediaIds },
  })
  syncSections(post.postId, post.media)
  return post
}

/** Aggiunge in fondo al post i media che non ha ancora. */
export async function addToPost(postId: string, mediaIds: string[]): Promise<SocialPostDto> {
  const post = await api.json<SocialPostDto>(`/social/posts/${postId}/media`, {
    method: 'POST',
    body: mediaIds,
  })
  syncSections(postId, post.media)
  return post
}

export async function updatePost(
  postId: string,
  request: UpdateSocialPostRequest,
): Promise<SocialPostDto> {
  const post = await api.json<SocialPostDto>(`/social/posts/${postId}`, {
    method: 'PUT',
    body: request,
  })
  syncSections(postId, post.media)
  return post
}

export async function getPost(postId: string): Promise<SocialPostDto> {
  return api.json<SocialPostDto>(`/social/posts/${postId}`)
}

export async function deletePost(postId: string): Promise<void> {
  await api.json(`/social/posts/${postId}`, { method: 'DELETE' })
  syncSections(postId, [])
}
