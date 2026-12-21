import { describe, expect, it } from 'vitest'
import type { TagInfo } from '@/stores/tags'
import type { ResolvedTag } from '../mediaInfo'
import { buildMetadataRequest, editableTags, findTagId, parseCoordinate } from '../metadataEdit'

const index = new Map<string, TagInfo>([
  ['album', { namespace: 'Etichetta', name: 'Album', source: 'FOLDER_PATH' }],
  ['people', { namespace: 'Persone', name: 'Nome', source: 'USER' }],
  ['exif-make', { namespace: 'EXIF', name: 'Make', source: 'FILE_METADATA' }],
])

describe('metadataEdit', () => {
  describe('given the tags of a media', () => {
    const tags: ResolvedTag[] = [
      { tagId: 'album', namespace: 'Etichetta', name: 'Album', value: 'Mare' },
      { tagId: 'exif-make', namespace: 'EXIF', name: 'Make', value: 'Apple' },
      { tagId: 'people', namespace: 'Persone', name: 'Nome', value: 'Anna' },
    ]

    describe('when the editable ones are taken', () => {
      it('then EXIF tags are left out', () => {
        expect(editableTags(tags).map((t) => t.value)).toEqual(['Mare', 'Anna'])
      })
    })
  })

  describe('given a namespace and a name', () => {
    it('then an existing tag is found ignoring case and spaces, EXIF excluded', () => {
      expect(findTagId(index, ' persone ', 'NOME')).toBe('people')
      expect(findTagId(index, 'EXIF', 'Make')).toBeNull()
      expect(findTagId(index, 'Luoghi', 'Città')).toBeNull()
    })
  })

  describe('given a coordinate typed by the user', () => {
    it('then comma and dot are accepted and out-of-range values rejected', () => {
      expect(parseCoordinate('45,4642', 90)).toBe(45.4642)
      expect(parseCoordinate(' 9.19 ', 180)).toBe(9.19)
      expect(parseCoordinate('91', 90)).toBeNull()
      expect(parseCoordinate('abc', 90)).toBeNull()
      expect(parseCoordinate('', 90)).toBeNull()
    })
  })

  describe('given an edited draft', () => {
    describe('when the request is built', () => {
      it('then the date becomes an instant and new tags carry namespace and name', () => {
        const request = buildMetadataRequest({
          takenAt: '2024-07-14T12:05',
          gps: { latitude: 45.5, longitude: 9.2, altitude: 120 },
          tags: [
            { tagId: 'album', namespace: 'Etichetta', name: 'Album', value: ' Mare ' },
            { tagId: null, namespace: 'Luoghi', name: 'Città', value: 'Milano' },
            { tagId: 'people', namespace: 'Persone', name: 'Nome', value: '   ' },
          ],
        })

        expect(request).toEqual({
          takenAt: '2024-07-14T10:05:00.000Z',
          gps: { latitude: 45.5, longitude: 9.2, altitude: 120 },
          tags: [
            { tagId: 'album', namespace: null, name: null, value: 'Mare' },
            { tagId: null, namespace: 'Luoghi', name: 'Città', value: 'Milano' },
          ],
        })
      })

      it('then duplicates are sent once', () => {
        const request = buildMetadataRequest({
          takenAt: '2024-07-14T12:05',
          gps: null,
          tags: [
            { tagId: 'album', namespace: 'Etichetta', name: 'Album', value: 'Mare' },
            { tagId: 'album', namespace: 'Etichetta', name: 'Album', value: 'Mare ' },
          ],
        })

        expect(request?.tags).toHaveLength(1)
        expect(request?.gps).toBeNull()
      })
    })

    describe('when the date is missing', () => {
      it('then there is no request', () => {
        expect(buildMetadataRequest({ takenAt: '', gps: null, tags: [] })).toBeNull()
      })
    })
  })
})
