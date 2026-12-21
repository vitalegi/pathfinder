import { describe, expect, it } from 'vitest'
import { endOfDayInRome, isIsoDate, startOfDayInRome } from '../dateFilter'

describe('dateFilter', () => {
  describe('given a winter day', () => {
    it('then the day starts and ends at midnight of Rome (UTC+1)', () => {
      expect(startOfDayInRome('2026-01-15')).toBe('2026-01-14T23:00:00.000Z')
      expect(endOfDayInRome('2026-01-15')).toBe('2026-01-15T22:59:59.999Z')
    })
  })

  describe('given a summer day', () => {
    it('then the day starts and ends at midnight of Rome (UTC+2)', () => {
      expect(startOfDayInRome('2026-07-15')).toBe('2026-07-14T22:00:00.000Z')
      expect(endOfDayInRome('2026-07-15')).toBe('2026-07-15T21:59:59.999Z')
    })
  })

  describe('given the day the clocks move forward', () => {
    it('then the day starts with winter time and ends with summer time', () => {
      expect(startOfDayInRome('2026-03-29')).toBe('2026-03-28T23:00:00.000Z')
      expect(endOfDayInRome('2026-03-29')).toBe('2026-03-29T21:59:59.999Z')
    })
  })

  describe('given the last day of the year', () => {
    it('then the end of the day is in the same year in Rome', () => {
      expect(endOfDayInRome('2026-12-31')).toBe('2026-12-31T22:59:59.999Z')
    })
  })

  describe('given text from the query string', () => {
    it('then only real calendar dates are accepted', () => {
      const values = ['2026-02-28', '2026-02-30', '2026-2-3', 'ieri', '', undefined, 42]

      expect(values.map(isIsoDate)).toEqual([true, false, false, false, false, false, false])
    })
  })
})
