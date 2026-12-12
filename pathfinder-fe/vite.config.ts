import { fileURLToPath, URL } from 'node:url'

import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import ui from '@nuxt/ui/vite'
import vueDevTools from 'vite-plugin-vue-devtools'

// https://vite.dev/config/
export default defineConfig({
  plugins: [
    vue(),
    ui({
      ui: {
        // stessi toni del tema Aura di PrimeVue usato in precedenza
        colors: { primary: 'emerald', neutral: 'slate' },
      },
      // L'app è sempre chiara: senza, Nuxt UI seguirebbe il tema scuro del sistema operativo.
      colorMode: false,
      // Le icone usate (scansione dei sorgenti, collezione @iconify-json/lucide) sono incluse nella
      // build: nessuna richiesta all'API di Iconify a runtime, coerente con il CSP.
      icon: { clientBundle: { scan: true } },
    }),
    vueDevTools(),
  ],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url)),
    },
    // Una sola copia di Vue, Pinia e Vue Router anche con i pacchetti @vitalegi collegati in locale
    // (pnpm link) durante lo sviluppo del kit.
    dedupe: ['vue', 'pinia', 'vue-router'],
  },
  server: {
    proxy: {
      // Servizio condiviso `auth` in locale (profilo per l'host localhost): prima di '/api', senza riscrittura del path
      '/api/auth': {
        target: 'http://localhost:8081',
        changeOrigin: true,
      },
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true,
        rewrite: (path) => path.replace(/^\/api/, ''),
      },
      '/media': {
        target: 'http://localhost:50101',
        changeOrigin: true,
        rewrite: (path) => path.replace(/^\/media/, ''),
      },
    },
  },
})
