import { mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'
import GalleryToolbar from '../GalleryToolbar.vue'
import { useSessionStore, type Permission } from '@/stores/session'

// Il menu reale è in un portale: qui basta l'elenco delle voci che riceve
const DropdownStub = {
  props: ['items'],
  template:
    '<ul><li v-for="item in items.flat()" :key="item.label">{{ item.label }}</li><slot /></ul>',
}

function mountToolbar(permissions: Permission[], props: Record<string, unknown> = {}) {
  useSessionStore().permissions = permissions
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/', name: 'home', component: { template: '<div />' } }],
  })
  return mount(GalleryToolbar, {
    props: { selectionMode: false, ...props },
    global: {
      plugins: [router],
      stubs: { DropdownMenu: DropdownStub, UDropdownMenu: DropdownStub },
    },
  })
}

describe('GalleryToolbar', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
  })

  describe('given a user who can delete', () => {
    it('then the sections include the trash', () => {
      const wrapper = mountToolbar(['VIEW_MEDIA', 'DELETE_MEDIA'])

      expect(wrapper.text()).toContain('Cestino')
    })
  })

  describe('given a user who manages the social content', () => {
    it('then the sections include "Social"', () => {
      const wrapper = mountToolbar(['VIEW_MEDIA', 'MANAGE_SOCIAL'])

      expect(wrapper.text()).toContain('Social')
    })
  })

  describe('given a user who can only read', () => {
    it('then the trash is not among the sections', () => {
      const wrapper = mountToolbar(['VIEW_MEDIA'])

      expect(wrapper.text()).toContain('Galleria')
      expect(wrapper.text()).toContain('Mi sento fortunato')
      expect(wrapper.text()).toContain('Mappa')
      expect(wrapper.text()).not.toContain('Cestino')
      expect(wrapper.text()).not.toContain('Social')
    })
  })

  describe('given the gallery was opened from the map', () => {
    describe('when "Mappa" is pressed', () => {
      it('then the way back is asked', async () => {
        const wrapper = mountToolbar(['VIEW_MEDIA'], { backLabel: 'Mappa' })

        await wrapper.find('[data-test="back"]').trigger('click')

        expect(wrapper.emitted('back')).toHaveLength(1)
      })
    })
  })

  describe('given no way back', () => {
    it('then there is no back button', () => {
      const wrapper = mountToolbar(['VIEW_MEDIA'])

      expect(wrapper.find('[data-test="back"]').exists()).toBe(false)
    })
  })
})
