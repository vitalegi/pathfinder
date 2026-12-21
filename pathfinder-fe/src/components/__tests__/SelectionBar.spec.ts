import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import SelectionBar from '../SelectionBar.vue'

function mountBar(canDownload: boolean, extra: { canDelete?: boolean; trash?: boolean } = {}) {
  return mount(SelectionBar, {
    props: { count: 2, canDownload, canDelete: false, ...extra },
    global: {
      stubs: {
        LockButton: {
          props: ['ariaLabel'],
          emits: ['click'],
          template: '<button :aria-label="ariaLabel" @click="$emit(\'click\')" />',
        },
      },
    },
  })
}

describe('SelectionBar', () => {
  describe('given the user can download', () => {
    describe('when download is clicked', () => {
      it('then it asks to download the selection', async () => {
        const wrapper = mountBar(true)

        await wrapper.find('[aria-label="Scarica"]').trigger('click')

        expect(wrapper.emitted('download')).toHaveLength(1)
        expect(wrapper.text()).toContain('2 selezionati')
      })
    })
  })

  describe('given the user cannot download', () => {
    it('then the download button is hidden', () => {
      const wrapper = mountBar(false)

      expect(wrapper.find('[aria-label="Scarica"]').exists()).toBe(false)
    })
  })

  describe('given the user can delete', () => {
    describe('when delete is clicked', () => {
      it('then it asks to delete the selection', async () => {
        const wrapper = mountBar(true, { canDelete: true })

        await wrapper.find('[aria-label="Elimina"]').trigger('click')

        expect(wrapper.emitted('delete')).toHaveLength(1)
      })
    })
  })

  describe('given the user cannot delete', () => {
    it('then the delete button is hidden', () => {
      const wrapper = mountBar(true)

      expect(wrapper.find('[aria-label="Elimina"]').exists()).toBe(false)
    })
  })

  describe('given the trash', () => {
    it('then it offers restore and delete forever instead of download and delete', async () => {
      const wrapper = mountBar(true, { canDelete: true, trash: true })

      await wrapper.find('[aria-label="Ripristina"]').trigger('click')
      await wrapper.find('[aria-label="Elimina definitivamente"]').trigger('click')

      expect(wrapper.emitted('restore')).toHaveLength(1)
      expect(wrapper.emitted('purge')).toHaveLength(1)
      expect(wrapper.find('[aria-label="Scarica"]').exists()).toBe(false)
      expect(wrapper.find('[aria-label="Elimina"]').exists()).toBe(false)
    })
  })
})
