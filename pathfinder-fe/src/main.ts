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

// Il service worker non è più usato: disinstalla quelli registrati dalle build
// precedenti e cancella le loro cache (vedi anche public/sw.js).
if ('serviceWorker' in navigator) {
  void navigator.serviceWorker
    .getRegistrations()
    .then((registrations) => Promise.all(registrations.map((r) => r.unregister())))
    .catch((error) => console.error('Disinstallazione service worker fallita', error))
}
if ('caches' in window) {
  void caches
    .keys()
    .then((names) => Promise.all(names.map((name) => caches.delete(name))))
    .catch((error) => console.error('Pulizia cache service worker fallita', error))
}

app.mount('#app')
