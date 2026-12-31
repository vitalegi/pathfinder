import { describe, expect, it } from 'vitest'
import { filtersFromQuery, filtersToQuery, mapViewFromQuery, mapViewToQuery } from '../galleryQuery'
import { defaultFilters } from '@/stores/media'

describe('galleryQuery', () => {
  describe('given filters with an area of the map', () => {
    describe('when they go to the query string and back', () => {
      it('then nothing is lost', () => {
        // given
        const filters = {
          ...defaultFilters(),
          kind: ['IMAGE' as const],
          takenFrom: '2026-08-01',
          post: 'IN_POST' as const,
          area: { minLat: 45.0001, maxLat: 45.25, minLon: 7.5, maxLon: 8.000123 },
        }
        // when
        const query = filtersToQuery(filters, { other: 'kept' })
        // then
        expect(query.area).toBe('45.0001,7.5,45.25,8.000123')
        expect(query.other).toBe('kept')
        expect(filtersFromQuery(query)).toEqual(filters)
      })
    })
  })

  describe('given no filters', () => {
    describe('when they go to the query string', () => {
      it('then only the order is written and the old filters are removed', () => {
        const query = filtersToQuery(defaultFilters(), { area: '1,2,3,4', tags: '[]' })

        expect(query).toEqual({ sort: 'desc' })
      })
    })
  })

  describe('given a malformed area in the query string', () => {
    describe('when it is read', () => {
      it('then the area is ignored', () => {
        expect(filtersFromQuery({ area: '45,abc,46,9' }).area).toBeNull()
        expect(filtersFromQuery({ area: '46,7,45,8' }).area).toBeNull()
        expect(filtersFromQuery({ area: '45,7,46' }).area).toBeNull()
      })
    })
  })

  describe('given a position of the map', () => {
    describe('when it goes to the query string and back', () => {
      it('then center and zoom are kept, rounded', () => {
        // when
        const at = mapViewToQuery({ center: [9.306286111, 45.655588888], zoom: 13.04321 })
        // then
        expect(at).toBe('45.65559,9.30629,13.04')
        expect(mapViewFromQuery(at)).toEqual({ center: [9.30629, 45.65559], zoom: 13.04 })
      })
    })

    describe('when the map is rotated', () => {
      it('then the bearing is the fourth value, between -180 and 180, and comes back', () => {
        // when
        const at = mapViewToQuery({ center: [9.3, 45.6], zoom: 13, bearing: 350.04 })
        // then
        expect(at).toBe('45.6,9.3,13,-10')
        expect(mapViewFromQuery(at)).toEqual({ center: [9.3, 45.6], zoom: 13, bearing: -10 })
      })
    })

    describe('when the map points north', () => {
      it('then there is no fourth value', () => {
        expect(mapViewToQuery({ center: [9.3, 45.6], zoom: 13, bearing: 0 })).toBe('45.6,9.3,13')
        expect(mapViewToQuery({ center: [9.3, 45.6], zoom: 13, bearing: 0.02 })).toBe('45.6,9.3,13')
      })
    })

    describe('when the value in the query string is malformed', () => {
      it('then it is ignored', () => {
        expect(mapViewFromQuery('45,9,3,abc')).toBeNull()
        expect(mapViewFromQuery('45,9,3,10,1')).toBeNull()
        expect(mapViewFromQuery('45,abc,3')).toBeNull()
        expect(mapViewFromQuery('95,9,3')).toBeNull()
        expect(mapViewFromQuery('45,9')).toBeNull()
        expect(mapViewFromQuery(undefined)).toBeNull()
      })
    })
  })
})
