import { DOMWrapper, flushPromises, mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it } from 'vitest'
import ui from '@nuxt/ui/vue-plugin'
import ConfirmDialog from '../ConfirmDialog.vue'

async function openDialog() {
  const wrapper = mount(ConfirmDialog, {
    props: {
      open: true,
      title: 'Spostare nel Cestino?',
      description: 'Potrai ripristinarlo entro 30 giorni.',
      confirmLabel: 'Elimina',
    },
    attachTo: document.body,
    global: { plugins: [ui] },
  })
  await flushPromises()
  // Il modale è in un teleport nel body
  return { wrapper, page: new DOMWrapper(document.body) }
}

describe('ConfirmDialog', () => {
  beforeEach(() => {
    document.body.innerHTML = ''
  })

  describe('given an open dialog', () => {
    it('then it shows the question and what will happen', async () => {
      const { page } = await openDialog()

      expect(page.text()).toContain('Spostare nel Cestino?')
      expect(page.text()).toContain('Potrai ripristinarlo entro 30 giorni.')
    })

    describe('when the action is confirmed', () => {
      it('then it asks to go on', async () => {
        const { wrapper, page } = await openDialog()

        await page.find('[data-test="confirm"]').trigger('click')

        expect(wrapper.emitted('confirm')).toHaveLength(1)
      })
    })

    describe('when it is cancelled', () => {
      it('then it closes without confirming', async () => {
        const { wrapper, page } = await openDialog()

        await page.find('[data-test="cancel"]').trigger('click')

        expect(wrapper.emitted('update:open')).toEqual([[false]])
        expect(wrapper.emitted('confirm')).toBeUndefined()
      })
    })
  })
})
