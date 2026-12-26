import { describe, expect, it } from 'vitest'
import { filtersFromQuery, filtersToQuery } from '../galleryQuery'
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
})
