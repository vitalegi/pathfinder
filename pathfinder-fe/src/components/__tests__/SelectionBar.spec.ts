import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import SelectionBar from '../SelectionBar.vue'

function mountBar(
  canDownload: boolean,
  extra: {
    canDelete?: boolean
    trash?: boolean
    canSocial?: boolean
    allInteresting?: boolean
  } = {},
) {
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
  describe('given a user who manages the social content', () => {
    describe('when the star is clicked on a selection not all interesting', () => {
      it('then it asks to mark the selection as interesting', async () => {
        const wrapper = mountBar(false, { canSocial: true, allInteresting: false })

        await wrapper.find('[aria-label="Segna come interessanti"]').trigger('click')

        expect(wrapper.emitted('interesting')).toEqual([[true]])
      })
    })

    describe('when the star is clicked on a selection all interesting', () => {
      it('then it asks to remove the mark', async () => {
        const wrapper = mountBar(false, { canSocial: true, allInteresting: true })

        await wrapper.find('[aria-label="Togli da interessanti"]').trigger('click')

        expect(wrapper.emitted('interesting')).toEqual([[false]])
      })
    })

    describe('when "Aggiungi a un post" is clicked', () => {
      it('then it asks to choose a post', async () => {
        const wrapper = mountBar(false, { canSocial: true })

        await wrapper.find('[aria-label="Aggiungi a un post"]').trigger('click')

        expect(wrapper.emitted('post')).toHaveLength(1)
      })
    })

    describe('when the selection is in the trash', () => {
      it('then the star is not shown', () => {
        const wrapper = mountBar(false, { canSocial: true, trash: true })

        expect(wrapper.find('[aria-label="Segna come interessanti"]').exists()).toBe(false)
        expect(wrapper.find('[aria-label="Aggiungi a un post"]').exists()).toBe(false)
      })
    })
  })

  describe('given a user who cannot manage the social content', () => {
    it('then the star is not shown', () => {
      const wrapper = mountBar(true)

      expect(wrapper.find('[aria-label="Segna come interessanti"]').exists()).toBe(false)
    })
  })

  describe('given some selected media', () => {
    it('then the bar shows only the actions, without the counter', () => {
      const wrapper = mountBar(true)

      expect(wrapper.text()).not.toContain('selezionat')
      expect(wrapper.find('[aria-label="Scarica"]').exists()).toBe(true)
    })
  })

  describe('given the user can download', () => {
    describe('when share is clicked', () => {
      it('then it asks to share the files of the selection', async () => {
        const wrapper = mountBar(true)

        await wrapper.find('[aria-label="Condividi"]').trigger('click')

        expect(wrapper.emitted('share')).toHaveLength(1)
      })
    })

    describe('when download is clicked', () => {
      it('then it asks to download the selection', async () => {
        const wrapper = mountBar(true)

        await wrapper.find('[aria-label="Scarica"]').trigger('click')

        expect(wrapper.emitted('download')).toHaveLength(1)
      })
    })
  })

  describe('given the user cannot download', () => {
    it('then the download and share buttons are hidden', () => {
      const wrapper = mountBar(false)

      expect(wrapper.find('[aria-label="Scarica"]').exists()).toBe(false)
      expect(wrapper.find('[aria-label="Condividi"]').exists()).toBe(false)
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
      expect(wrapper.find('[aria-label="Condividi"]').exists()).toBe(false)
      expect(wrapper.find('[aria-label="Elimina"]').exists()).toBe(false)
    })
  })
})
