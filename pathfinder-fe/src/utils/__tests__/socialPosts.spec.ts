import { describe, expect, it } from 'vitest'
import type { MediaSummaryDto, SocialPostSummaryDto } from '@/types/media'
import {
  groupPostsByStatus,
  moveItem,
  postHistory,
  publishedCount,
  tagFiltersOf,
} from '../socialPosts'

const post = (postId: string, status: SocialPostSummaryDto['status']) =>
  ({ postId, status }) as SocialPostSummaryDto

const media = (posts: MediaSummaryDto['posts']) => ({ mediaId: 'm', posts }) as MediaSummaryDto

describe('socialPosts', () => {
  describe('given posts in several states', () => {
    it('then they are grouped as drafts, ready and published, skipping the empty groups', () => {
      const groups = groupPostsByStatus([
        post('p1', 'PUBLISHED'),
        post('p2', 'DRAFT'),
        post('p3', 'PUBLISHED'),
      ])

      expect(groups.map((g) => [g.label, g.posts.map((p) => p.postId)])).toEqual([
        ['Bozze', ['p2']],
        ['Pubblicati', ['p1', 'p3']],
      ])
    })
  })

  describe('given an ordered list', () => {
    it('then an item moves by one position, in a new list', () => {
      const list = ['a', 'b', 'c']

      expect(moveItem(list, 0, 1)).toEqual(['b', 'a', 'c'])
      expect(moveItem(list, 2, -1)).toEqual(['a', 'c', 'b'])
      expect(list).toEqual(['a', 'b', 'c'])
    })

    it('then an item at the edge does not move', () => {
      expect(moveItem(['a', 'b'], 0, -1)).toEqual(['a', 'b'])
      expect(moveItem(['a', 'b'], 1, 1)).toEqual(['a', 'b'])
    })

    it('then an item can be dropped on another position', () => {
      expect(moveItem(['a', 'b', 'c', 'd'], 0, 2)).toEqual(['b', 'c', 'a', 'd'])
    })
  })

  describe('given the tags of a post', () => {
    it('then the gallery filter has the values of the same tag together (OR) and one filter per tag (AND)', () => {
      expect(
        tagFiltersOf([
          { tagId: 'album', value: 'Valmalenco' },
          { tagId: 'person', value: 'Marco' },
          { tagId: 'album', value: 'Sondrio' },
        ]),
      ).toEqual([
        { tagId: 'album', values: ['Valmalenco', 'Sondrio'] },
        { tagId: 'person', values: ['Marco'] },
      ])
    })
  })

  describe('given a media in a published post and in a draft', () => {
    const item = media([
      { postId: 'p1', title: 'Estate', status: 'PUBLISHED', publishDate: '2025-08-01' },
      { postId: 'p2', title: 'Bozza', status: 'DRAFT', publishDate: null },
      { postId: 'p3', title: 'Senza data', status: 'PUBLISHED', publishDate: null },
    ])

    it('then the history lists every post with its state', () => {
      expect(postHistory(item)).toEqual([
        'Pubblicato il 1 ago 2025 · Estate',
        'In bozza · Bozza',
        'Pubblicato · Senza data',
      ])
    })

    it('then it counts as already published', () => {
      expect(publishedCount([item, media([])])).toBe(1)
    })
  })

  describe('given a post ready to publish on a date', () => {
    it('then the history shows the planned date', () => {
      const item = media([
        { postId: 'p1', title: 'Natale', status: 'READY', publishDate: '2026-12-25' },
      ])

      expect(postHistory(item)).toEqual(['Da pubblicare il 25 dic 2026 · Natale'])
    })
  })
})
