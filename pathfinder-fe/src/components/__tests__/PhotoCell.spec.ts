import { mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import type { MediaSummaryDto } from '@/types/media'

vi.mock('@/api', () => ({ api: { json: vi.fn<() => Promise<unknown>>() } }))

const { default: PhotoCell } = await import('../PhotoCell.vue')
const { useSessionStore } = await import('@/stores/session')

function item(interesting: boolean): MediaSummaryDto {
  return {
    mediaId: 'm1',
    filename: 'a.jpg',
    kind: 'IMAGE',
    assets: [],
    tags: [],
    interesting,
  } as unknown as MediaSummaryDto
}

function mountCell(media: MediaSummaryDto) {
  return mount(PhotoCell, {
    props: { item: media, selectionMode: false, isSelected: false, selectionIndex: null },
    global: { stubs: { UButton: true, UIcon: true } },
  })
}

describe('PhotoCell', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
  })

  describe('given a user who manages the social content', () => {
    beforeEach(() => {
      useSessionStore().permissions = ['VIEW_MEDIA', 'MANAGE_SOCIAL']
    })

    it('then an interesting media shows the star badge', () => {
      expect(mountCell(item(true)).find('[data-test="interesting-badge"]').exists()).toBe(true)
    })

    it('then a media not interesting has no badge', () => {
      expect(mountCell(item(false)).find('[data-test="interesting-badge"]').exists()).toBe(false)
    })
  })

  describe('given a user who cannot manage the social content', () => {
    it('then no badge is shown, even on an interesting media', () => {
      useSessionStore().permissions = ['VIEW_MEDIA']

      expect(mountCell(item(true)).find('[data-test="interesting-badge"]').exists()).toBe(false)
    })
  })
})
