import { describe, expect, it } from 'vitest'
import { dateKeyInRome, dayInRome, formatDayLabel, groupByYear, yearInRome } from '../onThisDay'
import type { MediaSummaryDto } from '@/types/media'

function media(mediaId: string, takenAt: string | null): MediaSummaryDto {
  return {
    mediaId,
    filename: `${mediaId}.jpg`,
    kind: 'IMAGE',
    gpsLatitude: null,
    gpsLongitude: null,
    gpsAltitude: null,
    takenAt,
    width: null,
    height: null,
    sizeBytes: null,
    durationMilliseconds: null,
    contentType: null,
    assets: [],
    tags: [],
    interesting: false,
    posts: [],
  }
}

describe('dayInRome', () => {
  describe('given an instant that is still the previous day in UTC', () => {
    describe('when the day is computed', () => {
      it('then it uses the Rome calendar day', () => {
        // given: 12/12 23:30 UTC = 13/12 00:30 a Roma (CET)
        const now = new Date('2026-12-12T23:30:00Z')
        // when
        const day = dayInRome(now)
        // then
        expect(day).toEqual({ month: 12, day: 13 })
      })
    })
  })

  describe('given a summer instant', () => {
    describe('when the day is computed', () => {
      it('then it applies the CEST offset', () => {
        // given: 30/06 22:30 UTC = 01/07 00:30 a Roma (CEST)
        const now = new Date('2026-06-30T22:30:00Z')
        // when / then
        expect(dayInRome(now)).toEqual({ month: 7, day: 1 })
      })
    })
  })
})

describe('dateKeyInRome', () => {
  describe('given an instant that is still the previous day in UTC', () => {
    describe('when the key is computed', () => {
      it('then it is the Rome calendar date in ISO format', () => {
        // given: 31/12 23:30 UTC = 01/01 00:30 a Roma (CET)
        const now = new Date('2026-12-31T23:30:00Z')
        // when / then
        expect(dateKeyInRome(now)).toBe('2027-01-01')
      })
    })
  })
})

describe('formatDayLabel', () => {
  describe('given a month and a day', () => {
    describe('when the label is formatted', () => {
      it('then it writes the day and the Italian month name', () => {
        expect(formatDayLabel({ month: 12, day: 13 })).toBe('13 dicembre')
      })
    })
  })
})

describe('yearInRome', () => {
  describe('given a New Year night shot', () => {
    describe('when the year is computed', () => {
      it('then it is the Rome year, not the UTC one', () => {
        // 31/12 23:30 UTC = 01/01 00:30 a Roma
        expect(yearInRome('2023-12-31T23:30:00Z')).toBe(2024)
      })
    })
  })
})

describe('groupByYear', () => {
  describe('given media of different years in descending order', () => {
    describe('when they are grouped', () => {
      it('then it returns one section per year keeping the order', () => {
        // given
        const items = [
          media('a', '2025-12-13T10:00:00Z'),
          media('b', '2025-12-13T09:00:00Z'),
          media('c', '2021-12-13T10:00:00Z'),
        ]
        // when
        const sections = groupByYear(items)
        // then
        expect(sections.map((s) => [s.year, s.items.map((m) => m.mediaId)])).toEqual([
          [2025, ['a', 'b']],
          [2021, ['c']],
        ])
      })
    })
  })

  describe('given a media without date', () => {
    describe('when they are grouped', () => {
      it('then it is left out', () => {
        expect(groupByYear([media('a', null)])).toEqual([])
      })
    })
  })
})
