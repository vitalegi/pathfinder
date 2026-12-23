import { describe, expect, it } from 'vitest'
import type { MediaSummaryDto } from '@/types/media'
import type { TagInfo } from '@/stores/tags'
import {
  albums,
  describeTag,
  visibleTags,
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
  type ResolvedTag,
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
    interesting: false,
    posts: [],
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

describe('describeTag', () => {
  const exif = (name: string, value: string): ResolvedTag => ({
    tagId: name,
    namespace: 'EXIF',
    name,
    value,
  })

  it('translates known EXIF fields and formats their values', () => {
    expect(describeTag(exif('fNumber', '1.78'))).toEqual({ label: 'Apertura', value: 'ƒ/1,78' })
    expect(describeTag(exif('focalLength', '6.86'))).toEqual({
      label: 'Lunghezza focale',
      value: '6,86 mm',
    })
    expect(describeTag(exif('orientation', '6'))).toEqual({
      label: 'Orientamento',
      value: 'Ruotata di 90° orari',
    })
    expect(describeTag(exif('imageSize', '1932x2576'))).toEqual({
      label: 'Risoluzione originale',
      value: '1932 × 2576',
    })
    expect(describeTag(exif('hdr', '1'))).toEqual({ label: 'HDR', value: 'Sì' })
    expect(describeTag(exif('rotation', '90'))).toEqual({ label: 'Rotazione', value: '90°' })
    expect(describeTag(exif('mimeType', 'image/heic'))).toEqual({
      label: 'Tipo MIME',
      value: 'image/heic',
    })
  })

  it('matches names case-insensitively, for tags saved before the camelCase naming', () => {
    expect(describeTag(exif('LensModel', 'back camera')).label).toBe('Obiettivo')
  })

  it('keeps unknown EXIF fields, unparsable values and other namespaces unchanged', () => {
    expect(describeTag(exif('software', '17.5'))).toEqual({ label: 'software', value: '17.5' })
    expect(describeTag(exif('fNumber', 'n/d'))).toEqual({ label: 'Apertura', value: 'n/d' })
    expect(
      describeTag({ tagId: 'p', namespace: 'Persone', name: 'Persona', value: 'Marco' }),
    ).toEqual({
      label: 'Persona',
      value: 'Marco',
    })
  })

  it('orders EXIF fields as defined, unknown ones last', () => {
    const tags = [
      exif('mimeType', 'a'),
      exif('software', 'b'),
      exif('model', 'c'),
      exif('make', 'd'),
    ]
    const [group] = groupByNamespace(tags)
    expect(group!.tags.map((t) => t.name)).toEqual(['make', 'model', 'mimeType', 'software'])
  })

  it('hides EXIF fields already shown in the File section', () => {
    const tags = [exif('imageSize', '1x1'), exif('MIMEType', 'image/jpeg'), exif('make', 'Apple')]
    expect(visibleTags(tags).map((t) => t.name)).toEqual(['make'])
  })
})
