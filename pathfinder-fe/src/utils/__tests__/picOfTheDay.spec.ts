import { describe, expect, it } from 'vitest'
import type { MediaSummaryDto } from '@/types/media'
import { formatPicDay, photoHeight } from '../picOfTheDay'

describe('picOfTheDay', () => {
  describe('given the day of a pic', () => {
    it('then today and yesterday are named, older days show weekday and full date', () => {
      expect(formatPicDay('2026-12-23', '2026-12-23')).toBe('Oggi · 23 dicembre 2026')
      expect(formatPicDay('2026-12-22', '2026-12-23')).toBe('Ieri · 22 dicembre 2026')
      expect(formatPicDay('2026-01-01', '2026-12-23')).toBe('giovedì 1 gennaio 2026')
    })

    it('then yesterday is right across the turn of the year', () => {
      expect(formatPicDay('2025-12-31', '2026-01-01')).toBe('Ieri · 31 dicembre 2025')
    })
  })

  describe('given the width of the column', () => {
    const media = (width: number | null, height: number | null) =>
      ({ width, height }) as MediaSummaryDto

    it('then a landscape photo keeps its proportions', () => {
      expect(photoHeight(media(4000, 3000), 400)).toBe(300)
    })

    it('then a portrait photo is cut to 4:5, so it does not fill more than a screen', () => {
      expect(photoHeight(media(3000, 4000), 400)).toBe(500)
    })

    it('then a very wide panorama is not thinner than 2:1', () => {
      expect(photoHeight(media(8000, 1000), 400)).toBe(200)
    })

    it('then without dimensions it is square', () => {
      expect(photoHeight(media(null, null), 400)).toBe(400)
    })
  })
})
