import { fileURLToPath } from 'node:url'
import { mergeConfig, defineConfig, configDefaults } from 'vitest/config'
import viteConfig from './vite.config'

export default mergeConfig(
  viteConfig,
  defineConfig({
    test: {
      environment: 'jsdom',
      exclude: [...configDefaults.exclude, 'e2e/**'],
      root: fileURLToPath(new URL('./', import.meta.url)),
      server: {
        deps: {
          // I pacchetti @vitalegi 0.1.0 hanno import interni senza estensione (pensati per un bundler):
          // Vitest deve trasformarli con Vite invece di caricarli direttamente con Node.
          inline: [/@vitalegi\//],
        },
      },
    },
  }),
)
