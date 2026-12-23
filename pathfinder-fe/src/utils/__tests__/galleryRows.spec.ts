import { describe, expect, it } from 'vitest'
import type { MediaSummaryDto } from '@/types/media'
import { buildRows, type GridRow } from '../galleryRows'

function media(mediaId: string, takenAt = '2026-06-01T10:00:00Z'): MediaSummaryDto {
  return { mediaId, takenAt } as MediaSummaryDto
}

function describeRows(rows: GridRow[]): (string | string[])[] {
  return rows.map((row) => (row.kind === 'header' ? row.label : row.items.map((m) => m.mediaId)))
}

describe('buildRows', () => {
  describe('given a plain grid', () => {
    it('then the media fill rows of the given number of columns', () => {
      const rows = buildRows([media('a'), media('b'), media('c'), media('d')], 3, {})
      expect(describeRows(rows)).toEqual([['a', 'b', 'c'], ['d']])
    })
  })

  describe('given sections by year', () => {
    it('then each year has its header and its own rows', () => {
      const items = [media('a', '2025-12-23T10:00:00Z'), media('b', '2024-12-23T10:00:00Z')]
      const rows = buildRows(items, 3, { sectionsByYear: true })
      expect(describeRows(rows)).toEqual(['2025', ['a'], '2024', ['b']])
    })
  })

  describe('given captions for each media', () => {
    it('then every media has its own row, under its caption, whatever the columns', () => {
      const rows = buildRows([media('a'), media('b')], 3, {
        captions: { a: 'Oggi · 23 dicembre 2026', b: 'Ieri · 22 dicembre 2026' },
      })
      expect(describeRows(rows)).toEqual([
        'Oggi · 23 dicembre 2026',
        ['a'],
        'Ieri · 22 dicembre 2026',
        ['b'],
      ])
    })
  })
})
