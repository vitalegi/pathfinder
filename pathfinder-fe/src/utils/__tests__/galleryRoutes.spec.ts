import { describe, expect, it } from 'vitest'
import { gridRoute, viewerRoute } from '../galleryRoutes'

describe('galleryRoutes', () => {
  describe('given the gallery', () => {
    it('then the grid is the home and a media opens on /gallery/:mediaId', () => {
      expect(gridRoute('gallery')).toEqual({ name: 'home', params: {} })
      expect(viewerRoute('gallery', 'm42')).toEqual({
        name: 'gallery-media',
        params: { mediaId: 'm42' },
      })
    })
  })

  describe('given a section with an optional media in its path', () => {
    it('then grid and viewer use the same route', () => {
      expect(gridRoute('onThisDay')).toEqual({ name: 'on-this-day', params: {} })
      expect(viewerRoute('picsOfTheDay', 'm42')).toEqual({
        name: 'pics-of-the-day',
        params: { mediaId: 'm42' },
      })
    })
  })
})
