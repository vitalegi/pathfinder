import { DOMWrapper, flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it } from 'vitest'
import ui from '@nuxt/ui/vue-plugin'
import type { MediaSummaryDto } from '@/types/media'
import type { ResolvedTag } from '@/utils/mediaInfo'
import type { UpdateMediaMetadataRequest } from '@/utils/metadataEdit'
import { useTagsStore } from '@/stores/tags'
import MediaEditForm from '../MediaEditForm.vue'

const media = {
  mediaId: 'm1',
  filename: 'IMG_1.jpg',
  takenAt: '2024-07-14T10:05:00Z',
  gpsLatitude: 45.5,
  gpsLongitude: 9.2,
  gpsAltitude: 120,
} as MediaSummaryDto

const tags: ResolvedTag[] = [
  { tagId: 'album', namespace: 'Etichetta', name: 'Album', value: 'Mare' },
  { tagId: 'people', namespace: 'Persone', name: 'Nome', value: 'Anna' },
  { tagId: 'make', namespace: 'EXIF', name: 'Make', value: 'Apple' },
]

async function openForm() {
  setActivePinia(createPinia())
  useTagsStore().namespaces = [
    {
      namespace: 'Etichetta',
      tags: [{ tagId: 'album', name: 'Album', source: 'FOLDER_PATH', values: ['Mare', 'Monti'] }],
    },
    {
      namespace: 'Persone',
      tags: [{ tagId: 'people', name: 'Nome', source: 'USER', values: ['Anna', 'Luca'] }],
    },
    {
      namespace: 'EXIF',
      tags: [{ tagId: 'make', name: 'Make', source: 'FILE_METADATA', values: [] }],
    },
  ]
  const wrapper = mount(MediaEditForm, {
    props: { open: true, media, tags },
    attachTo: document.body,
    global: { plugins: [ui] },
  })
  await flushPromises()
  return { wrapper, page: new DOMWrapper(document.body) }
}

function input(page: DOMWrapper<Element>, name: string) {
  return page.find(`input[data-test="${name}"]`)
}

async function save(
  wrapper: Awaited<ReturnType<typeof openForm>>['wrapper'],
  page: DOMWrapper<Element>,
) {
  await page.find('[data-test="save"]').trigger('click')
  const emitted = wrapper.emitted('save') as [UpdateMediaMetadataRequest][] | undefined
  return emitted?.[0]?.[0]
}

describe('MediaEditForm', () => {
  beforeEach(() => {
    document.body.innerHTML = ''
  })

  describe('given the form opened on a media', () => {
    it('then it shows the date in Rome time and the current position', async () => {
      const { page } = await openForm()

      expect((input(page, 'taken-at').element as HTMLInputElement).value).toBe('2024-07-14T12:05')
      expect((input(page, 'latitude').element as HTMLInputElement).value).toBe('45.5')
      expect((input(page, 'longitude').element as HTMLInputElement).value).toBe('9.2')
    })

    it('then EXIF tags are not editable', async () => {
      const { page } = await openForm()

      expect(page.text()).toContain('Mare')
      expect(page.text()).toContain('Anna')
      expect(page.text()).not.toContain('Apple')
    })

    describe('when it is saved without changes', () => {
      it('then the request keeps date, position with altitude and the non-EXIF tags', async () => {
        const { wrapper, page } = await openForm()

        const request = await save(wrapper, page)

        expect(request).toEqual({
          takenAt: '2024-07-14T10:05:00.000Z',
          gps: { latitude: 45.5, longitude: 9.2, altitude: 120 },
          tags: [
            { tagId: 'album', namespace: null, name: null, value: 'Mare' },
            { tagId: 'people', namespace: null, name: null, value: 'Anna' },
          ],
        })
      })
    })

    describe('when date and position are changed', () => {
      it('then the new values are sent and the old altitude is dropped', async () => {
        const { wrapper, page } = await openForm()

        await input(page, 'taken-at').setValue('2024-01-03T00:30')
        await input(page, 'latitude').setValue('41,9')
        await input(page, 'longitude').setValue('12.5')
        const request = await save(wrapper, page)

        expect(request?.takenAt).toBe('2024-01-02T23:30:00.000Z')
        expect(request?.gps).toEqual({ latitude: 41.9, longitude: 12.5, altitude: null })
      })
    })

    describe('when the position is removed', () => {
      it('then no position is sent', async () => {
        const { wrapper, page } = await openForm()

        await page.find('[data-test="clear-gps"]').trigger('click')
        const request = await save(wrapper, page)

        expect(request?.gps).toBeNull()
      })
    })

    describe('when the latitude is out of range', () => {
      it('then it cannot be saved', async () => {
        const { wrapper, page } = await openForm()

        await input(page, 'latitude').setValue('95')

        expect(page.text()).toContain('Coordinate non valide')
        expect(page.find('[data-test="save"]').attributes('disabled')).toBeDefined()
        expect(await save(wrapper, page)).toBeUndefined()
      })
    })

    describe('when an album is removed and another added', () => {
      it('then the album list is replaced, reusing the album tag', async () => {
        const { wrapper, page } = await openForm()

        await page.find('[data-test="remove-album"]').trigger('click')
        await input(page, 'new-album').setValue('Monti')
        await page.find('[data-test="add-album"]').trigger('click')
        const request = await save(wrapper, page)

        expect(request?.tags).toEqual([
          { tagId: 'people', namespace: null, name: null, value: 'Anna' },
          { tagId: 'album', namespace: null, name: null, value: 'Monti' },
        ])
      })
    })

    describe('when tags are added', () => {
      it('then an existing tag is reused by namespace and name, a new one is created', async () => {
        const { wrapper, page } = await openForm()

        await input(page, 'new-tag-namespace').setValue('persone')
        await input(page, 'new-tag-name').setValue('nome')
        await input(page, 'new-tag-value').setValue('Luca')
        await page.find('[data-test="add-tag"]').trigger('click')
        await input(page, 'new-tag-namespace').setValue('Luoghi')
        await input(page, 'new-tag-name').setValue('Città')
        await input(page, 'new-tag-value').setValue('Milano')
        await page.find('[data-test="add-tag"]').trigger('click')
        const request = await save(wrapper, page)

        expect(request?.tags).toEqual([
          { tagId: 'album', namespace: null, name: null, value: 'Mare' },
          { tagId: 'people', namespace: null, name: null, value: 'Anna' },
          { tagId: 'people', namespace: null, name: null, value: 'Luca' },
          { tagId: null, namespace: 'Luoghi', name: 'Città', value: 'Milano' },
        ])
      })
    })

    describe('when a tag is removed', () => {
      it('then it is not sent', async () => {
        const { wrapper, page } = await openForm()

        await page.find('[data-test="remove-tag"]').trigger('click')
        const request = await save(wrapper, page)

        expect(request?.tags.map((t) => t.value)).toEqual(['Mare'])
      })
    })

    describe('when the date is cleared', () => {
      it('then it cannot be saved', async () => {
        const { page } = await openForm()

        await input(page, 'taken-at').setValue('')

        expect(page.find('[data-test="save"]').attributes('disabled')).toBeDefined()
      })
    })
  })
})
