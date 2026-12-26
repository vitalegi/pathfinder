import { DOMWrapper, flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import ui from '@nuxt/ui/vue-plugin'

vi.mock('@/api', () => ({ api: { json: vi.fn<() => Promise<unknown[]>>(async () => []) } }))

const { default: FilterSheet } = await import('../FilterSheet.vue')
const { useTagsStore } = await import('@/stores/tags')

type Props = {
  takenFrom?: string | null
  takenTo?: string | null
  interesting?: boolean
  post?: 'IN_POST' | 'PUBLISHED' | 'NEVER_PUBLISHED' | null
  canSocial?: boolean
  hideInteresting?: boolean
  area?: { minLat: number; maxLat: number; minLon: number; maxLon: number } | null
}

async function openSheet(props: Props = {}) {
  const wrapper = mount(FilterSheet, {
    props: {
      visible: false,
      tagFilters: [],
      sortDir: 'desc' as const,
      kind: [],
      takenFrom: props.takenFrom ?? null,
      takenTo: props.takenTo ?? null,
      interesting: props.interesting ?? false,
      post: props.post ?? null,
      canSocial: props.canSocial ?? false,
      hideInteresting: props.hideInteresting ?? false,
      area: props.area ?? null,
    },
    attachTo: document.body,
    global: { plugins: [ui] },
  })
  await wrapper.setProps({ visible: true })
  await flushPromises()
  // Il drawer è in un teleport nel body
  const page = new DOMWrapper(document.body)
  return { wrapper, page }
}

function applied({ wrapper }: Awaited<ReturnType<typeof openSheet>>) {
  return wrapper.emitted('apply')?.[0]?.[0] as {
    takenFrom: string | null
    takenTo: string | null
    interesting: boolean
    post: string | null
    area: unknown
  }
}

describe('FilterSheet', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    document.body.innerHTML = ''
  })

  describe('given tags already loaded by another filter panel (e.g. the map)', () => {
    describe('when this panel is opened', () => {
      it('then the tag values can be chosen', async () => {
        useTagsStore().$patch({
          loaded: true,
          namespaces: [
            {
              namespace: 'Etichetta',
              tags: [{ tagId: 't1', name: 'Album', source: 'FOLDER_PATH', values: ['Mare'] }],
            },
          ],
        })

        const sheet = await openSheet()

        expect(sheet.page.text()).toContain('Mare')
      })
    })
  })

  describe('given a user who manages the social content', () => {
    describe('when "Solo interessanti" is checked and applied', () => {
      it('then only the interesting media are asked for', async () => {
        const sheet = await openSheet({ canSocial: true })

        await sheet.page.find('[data-test="only-interesting"]').trigger('click')
        await sheet.page.find('[data-test="apply"]').trigger('click')

        expect(applied(sheet)).toMatchObject({ interesting: true })
      })
    })

    describe('when "Mai pubblicati" is chosen and applied', () => {
      it('then only the media never published are asked for', async () => {
        const sheet = await openSheet({ canSocial: true })

        await sheet.page.find('[data-test="post-NEVER_PUBLISHED"]').trigger('click')
        await sheet.page.find('[data-test="apply"]').trigger('click')

        expect(applied(sheet)).toMatchObject({ post: 'NEVER_PUBLISHED' })
      })
    })

    describe('when the filters are reset and applied', () => {
      it('then the social filters are removed too', async () => {
        const sheet = await openSheet({ canSocial: true, interesting: true, post: 'PUBLISHED' })

        await sheet.page.find('[data-test="reset"]').trigger('click')
        await sheet.page.find('[data-test="apply"]').trigger('click')

        expect(applied(sheet)).toMatchObject({ interesting: false, post: null })
      })
    })
  })

  describe('given the "Interessanti" section, where every media is interesting', () => {
    describe('when the filters are open', () => {
      it('then "Solo interessanti" is not shown but the post filter is', async () => {
        const sheet = await openSheet({ canSocial: true, hideInteresting: true })

        expect(sheet.page.find('[data-test="only-interesting"]').exists()).toBe(false)
        expect(sheet.page.find('[data-test="post-NEVER_PUBLISHED"]').exists()).toBe(true)
      })
    })
  })

  describe('given an area chosen on the map', () => {
    const area = { minLat: 45, maxLat: 46, minLon: 7, maxLon: 8 }

    describe('when the filters are applied', () => {
      it('then the area is kept', async () => {
        const sheet = await openSheet({ area })

        expect(sheet.page.find('[data-test="area"]').exists()).toBe(true)
        await sheet.page.find('[data-test="apply"]').trigger('click')

        expect(applied(sheet).area).toEqual(area)
      })
    })

    describe('when the area is removed and the filters applied', () => {
      it('then the search has no area', async () => {
        const sheet = await openSheet({ area })

        await sheet.page.find('[data-test="remove-area"]').trigger('click')
        await sheet.page.find('[data-test="apply"]').trigger('click')

        expect(applied(sheet).area).toBeNull()
      })
    })
  })

  describe('given no area', () => {
    it('then the area is not shown', async () => {
      const sheet = await openSheet()

      expect(sheet.page.find('[data-test="area"]').exists()).toBe(false)
    })
  })

  describe('given a user who cannot manage the social content', () => {
    it('then the "Social" filter is not shown', async () => {
      const sheet = await openSheet()

      expect(sheet.page.find('[data-test="only-interesting"]').exists()).toBe(false)
    })
  })

  describe('given no dates', () => {
    describe('when only the start date is chosen and applied', () => {
      it('then it applies the start date without an end date', async () => {
        const sheet = await openSheet()

        await sheet.page.find('input[data-test="taken-from"]').setValue('2026-01-15')
        await sheet.page.find('[data-test="apply"]').trigger('click')

        expect(applied(sheet)).toMatchObject({ takenFrom: '2026-01-15', takenTo: null })
      })
    })
  })

  describe('given both dates', () => {
    describe('when the filters are reset and applied', () => {
      it('then no date is applied', async () => {
        const sheet = await openSheet({ takenFrom: '2026-01-15', takenTo: '2026-02-01' })

        await sheet.page.find('[data-test="reset"]').trigger('click')
        await sheet.page.find('[data-test="apply"]').trigger('click')

        expect(applied(sheet)).toMatchObject({ takenFrom: null, takenTo: null })
      })
    })

    describe('when the end date is before the start date', () => {
      it('then it explains the error and cannot be applied', async () => {
        const sheet = await openSheet({ takenFrom: '2026-02-01' })

        await sheet.page.find('input[data-test="taken-to"]').setValue('2026-01-15')

        expect(sheet.page.text()).toContain('La data di fine è prima della data di inizio')
        expect(sheet.page.find('[data-test="apply"]').attributes('disabled')).toBeDefined()
      })
    })
  })
})
