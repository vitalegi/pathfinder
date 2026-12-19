import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import SelectionBar from '../SelectionBar.vue'

function mountBar(canDownload: boolean) {
  return mount(SelectionBar, {
    props: { count: 2, canDownload },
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
})
