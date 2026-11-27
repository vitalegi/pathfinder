import { describe, expect, it } from 'vitest'
import type { MediaSummaryDto } from '@/types/media'
import type { TagInfo } from '@/stores/tags'
import {
  albums,
  camera,
  formatBytes,
  formatContentType,
  formatCoordinates,
  formatDuration,
  formatMegapixels,
  groupByNamespace,
  mapsUrl,
  resolveTags,
  shootingParams,
  summaryLine,
} from '@/utils/mediaInfo'

const index = new Map<string, TagInfo>([
  ['album', { namespace: 'Etichetta', name: 'Album', source: 'FOLDER_PATH' }],
  ['make', { namespace: 'EXIF', name: 'make', source: 'FILE_METADATA' }],
  ['model', { namespace: 'EXIF', name: 'model', source: 'FILE_METADATA' }],
  ['fNumber', { namespace: 'EXIF', name: 'fNumber', source: 'FILE_METADATA' }],
  ['iso', { namespace: 'EXIF', name: 'iso', source: 'FILE_METADATA' }],
  ['person', { namespace: 'Persone', name: 'Persona', source: 'USER' }],
])

function media(overrides: Partial<MediaSummaryDto> = {}): MediaSummaryDto {
  return {
    mediaId: 'm1',
    filename: 'IMG_6998.jpeg',
    kind: 'IMAGE',
    gpsLatitude: 46.28912,
    gpsLongitude: 9.83118,
    gpsAltitude: 1540.4,
    takenAt: '2025-07-12T16:42:00Z',
    width: 1932,
    height: 2576,
    sizeBytes: 2_412_000,
    durationMilliseconds: null,
    contentType: 'image/jpeg',
    assets: [],
    tags: [
      { tagId: 'album', value: 'Valmalenco' },
      { tagId: 'make', value: 'Apple' },
      { tagId: 'model', value: 'iPhone 15 Pro' },
      { tagId: 'fNumber', value: '1.78' },
      { tagId: 'iso', value: '64' },
      { tagId: 'person', value: 'Marco' },
      { tagId: 'unknown', value: 'ignorato' },
    ],
    ...overrides,
  }
}

describe('mediaInfo', () => {
  it('resolves tags through the index, skipping unknown ids', () => {
    const tags = resolveTags(media(), index)
    expect(tags).toHaveLength(6)
    expect(tags.find((t) => t.tagId === 'album')).toMatchObject({
      namespace: 'Etichetta',
      name: 'Album',
    })
  })

  it('tolerates a media without tags field', () => {
    const m = media()
    // risposta di un backend non ancora aggiornato
    delete (m as Partial<MediaSummaryDto>).tags
    expect(resolveTags(m, index)).toEqual([])
  })

  it('extracts albums and camera', () => {
    const tags = resolveTags(media(), index)
    expect(albums(tags)).toEqual(['Valmalenco'])
    expect(camera(tags)).toBe('iPhone 15 Pro')
    expect(shootingParams(tags)).toBe('ƒ/1,78 · ISO 64')
  })

  it('falls back to the make when the model is missing', () => {
    const m = media({ tags: [{ tagId: 'make', value: 'samsung' }] })
    expect(camera(resolveTags(m, index))).toBe('samsung')
  })

  it('groups tags with albums first and EXIF last', () => {
    const groups = groupByNamespace(resolveTags(media(), index))
    expect(groups.map((g) => g.namespace)).toEqual(['Etichetta', 'Persone', 'EXIF'])
  })

  it('builds the summary line with date and album', () => {
    const tags = resolveTags(media(), index)
    const line = summaryLine(media(), tags)
    expect(line).toMatch(/^12 lug 2025, \d{2}:42 · Valmalenco$/)
  })

  it('shows the extra album count and falls back to the filename', () => {
    const two = media({
      tags: [
        { tagId: 'album', value: 'A' },
        { tagId: 'album', value: 'B' },
      ],
    })
    expect(summaryLine(two, resolveTags(two, index))).toMatch(/· A \+1$/)

    const empty = media({ takenAt: null, tags: [] })
    expect(summaryLine(empty, [])).toBe('IMG_6998.jpeg')
  })

  it('formats sizes, durations and types', () => {
    expect(formatBytes(2_412_000)).toBe('2,4 MB')
    expect(formatBytes(512)).toBe('512 B')
    expect(formatDuration(42_000)).toBe('0:42')
    expect(formatDuration(3_725_000)).toBe('1:02:05')
    expect(formatMegapixels(1932, 2576)).toBe('5 MP')
    expect(formatContentType('video/quicktime')).toBe('MOV')
    expect(formatContentType('image/jpeg')).toBe('JPEG')
  })

  it('formats coordinates and map links only when both are present', () => {
    expect(formatCoordinates(media())).toBe('46.2891, 9.8312')
    expect(mapsUrl(media())).toContain('query=46.28912,9.83118')
    expect(mapsUrl(media({ gpsLongitude: null }))).toBeUndefined()
  })
})
