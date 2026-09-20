import './assets/main.css'
import 'primeicons/primeicons.css'

import { createApp } from 'vue'
import { createPinia } from 'pinia'

import App from './App.vue'
import router from './router'
import { useAuthStore } from './stores/auth'
import { usePwaStore } from './stores/pwa'

import PrimeVue from 'primevue/config'
import Aura from '@primeuix/themes/aura'

const app = createApp(App)
const pinia = createPinia()

app.use(pinia)
app.use(router)

app.use(PrimeVue, {
  theme: {
    preset: Aura,
  },
  license: import.meta.env.VITE_PRIMEUI_LICENSE,
})

const auth = useAuthStore()
void auth.refresh() // fire-and-forget: rigenera l'access token dal cookie dopo un reload
auth.startProactiveRefresh()

// Prompt custom "Aggiungi a Home Screen": intercettiamo l'evento nativo del
// browser per non mostrare il prompt automatico, e lo riusiamo dal nostro banner
const pwa = usePwaStore()
window.addEventListener('beforeinstallprompt', (event) => {
  event.preventDefault()
  pwa.captureInstallPrompt(event as never)
})

// Registrazione service worker per la cache degli asset media presigned
if ('serviceWorker' in navigator) {
  navigator.serviceWorker.addEventListener('message', (event) => {
    if (event.data?.type === 'sw-log') {
      console.debug('[SW]', ...event.data.args)
    }
  })

  window.addEventListener('load', () => {
    navigator.serviceWorker
      .register('/sw.js') //
      .then((ok) => {
        console.debug('Registrazione service worker riuscita')
      })
      .catch((error) => {
        console.error('Registrazione service worker fallita', error)
      })
  })
}

app.mount('#app')
