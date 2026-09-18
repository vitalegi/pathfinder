import { defineStore } from 'pinia'

interface BeforeInstallPromptEvent extends Event {
  prompt: () => Promise<void>
  userChoice: Promise<{ outcome: 'accepted' | 'dismissed' }>
}

interface PwaState {
  deferredPrompt: BeforeInstallPromptEvent | null
  dismissed: boolean
}

const DISMISSED_STORAGE_KEY = 'pathfinder_install_prompt_dismissed'

export const usePwaStore = defineStore('pwa', {
  state: (): PwaState => ({
    deferredPrompt: null,
    // persistito: se l'utente l'ha già chiuso una volta, non ripresentarlo più
    dismissed: localStorage.getItem(DISMISSED_STORAGE_KEY) === 'true',
  }),

  getters: {
    canInstall: (state) => !!state.deferredPrompt && !state.dismissed,
  },

  actions: {
    captureInstallPrompt(event: BeforeInstallPromptEvent) {
      this.deferredPrompt = event
    },

    async promptInstall() {
      if (!this.deferredPrompt) return
      await this.deferredPrompt.prompt()
      await this.deferredPrompt.userChoice
      // Il browser lo consuma dopo un utilizzo: non è più riutilizzabile
      this.deferredPrompt = null
    },

    dismiss() {
      this.dismissed = true
      localStorage.setItem(DISMISSED_STORAGE_KEY, 'true')
    },
  },
})
