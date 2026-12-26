import { describe, expect, it } from 'vitest'
import { clusterArea, coverUrl, unionArea, visibleArea } from '../mapGeometry'
import type { MediaClusterDto, MediaSummaryDto } from '@/types/media'

const cluster = (over: Partial<MediaClusterDto> = {}): MediaClusterDto => ({
  latitude: 45,
  longitude: 8,
  count: 3,
  minLat: 44.9,
  maxLat: 45.1,
  minLon: 7.9,
  maxLon: 8.1,
  cover: null,
  ...over,
})

describe('mapGeometry', () => {
  describe('given the bounds of a map zoomed out beyond the world', () => {
    describe('when the visible area is computed', () => {
      it('then it is limited to the world', () => {
        expect(visibleArea({ west: -250, south: -89, east: 400, north: 89 })).toEqual({
          minLat: -85,
          maxLat: 85,
          minLon: -180,
          maxLon: 180,
        })
      })
    })
  })

  describe('given a group', () => {
    describe('when its area is asked', () => {
      it('then it is the rectangle with all its media', () => {
        expect(clusterArea(cluster())).toEqual({
          minLat: 44.9,
          maxLat: 45.1,
          minLon: 7.9,
          maxLon: 8.1,
        })
      })
    })
  })

  describe('given several groups', () => {
    describe('when their union is asked', () => {
      it('then it contains them all, or is null without groups', () => {
        const all = unionArea([
          cluster(),
          cluster({ minLat: 40, maxLat: 41, minLon: 12, maxLon: 13 }),
        ])

        expect(all).toEqual({ minLat: 40, maxLat: 45.1, minLon: 7.9, maxLon: 13 })
        expect(unionArea([])).toBeNull()
      })
    })
  })

  describe('given a cover with a small thumbnail', () => {
    describe('when its url is asked', () => {
      it('then it is the small thumbnail, or null without cover', () => {
        const cover = {
          assets: [
            { mediaAssetType: 'PREVIEW', url: 'https://x/preview' },
            { mediaAssetType: 'THUMB_SMALL', url: 'https://x/thumb' },
          ],
        } as unknown as MediaSummaryDto

        expect(coverUrl(cluster({ cover }))).toBe('https://x/thumb')
        expect(coverUrl(cluster())).toBeNull()
      })
    })
  })
})
