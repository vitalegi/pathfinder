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

  describe('given "Mi sento fortunato"', () => {
    it('then a media opens on /lucky/:mediaId and closing the viewer goes back to the gallery', () => {
      expect(viewerRoute('lucky', 'm42')).toEqual({ name: 'lucky', params: { mediaId: 'm42' } })
      expect(gridRoute('lucky')).toEqual({ name: 'home', params: {} })
    })
  })

  describe('given the "Social" section', () => {
    it('then grid and viewer use /social/:mediaId?', () => {
      expect(gridRoute('social')).toEqual({ name: 'social', params: {} })
      expect(viewerRoute('social', 'm42')).toEqual({ name: 'social', params: { mediaId: 'm42' } })
    })
  })

  describe('given a section with an optional media in its path', () => {
    it('then grid and viewer use the same route', () => {
      expect(gridRoute('onThisDay')).toEqual({ name: 'on-this-day', params: {} })
      expect(viewerRoute('picOfTheDay', 'm42')).toEqual({
        name: 'pic-of-the-day',
        params: { mediaId: 'm42' },
      })
    })
  })
})
