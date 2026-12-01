# pathfinder-fe

This template should help get you started developing with Vue 3 in Vite.

## Recommended IDE Setup

[VS Code](https://code.visualstudio.com/) + [Vue (Official)](https://marketplace.visualstudio.com/items?itemName=Vue.volar) (and disable Vetur).

## Recommended Browser Setup

- Chromium-based browsers (Chrome, Edge, Brave, etc.):
  - [Vue.js devtools](https://chromewebstore.google.com/detail/vuejs-devtools/nhdogjmejiglipccpnnnanhbledajbpd)
  - [Turn on Custom Object Formatter in Chrome DevTools](http://bit.ly/object-formatters)
- Firefox:
  - [Vue.js devtools](https://addons.mozilla.org/en-US/firefox/addon/vue-js-devtools/)
  - [Turn on Custom Object Formatter in Firefox DevTools](https://fxdx.dev/firefox-devtools-custom-object-formatters/)

## Type Support for `.vue` Imports in TS

TypeScript cannot handle type information for `.vue` imports by default, so we replace the `tsc` CLI with `vue-tsc` for type checking. In editors, we need [Volar](https://marketplace.visualstudio.com/items?itemName=Vue.volar) to make the TypeScript language service aware of `.vue` types.

## Customize configuration

See [Vite Configuration Reference](https://vite.dev/config/).

## Project Setup

```sh
pnpm install
```

I pacchetti `@vitalegi/*` (vue-kit) arrivano da GitHub Packages. Il `.npmrc` del progetto indica solo il
registry: il token sta nella configurazione utente, perché pnpm 12 ignora le credenziali con variabili nei file
versionati.

- PC: in `~/.npmrc` (Windows: `C:\Users\<utente>\.npmrc`) la riga
  `//npm.pkg.github.com/:_authToken=${GITHUB_PACKAGES_TOKEN}`, con un token GitHub _classic_ con scope `read:packages`.
- CI: `actions/setup-node` con `registry-url` e `NODE_AUTH_TOKEN` = `GITHUB_TOKEN` della workflow.

Dettagli nel README di `vitalegi/vue-kit`.

### Compile and Hot-Reload for Development

```sh
pnpm dev
```

### Type-Check, Compile and Minify for Production

```sh
pnpm build
```

### Run Unit Tests with [Vitest](https://vitest.dev/)

```sh
pnpm test:unit
```

### Lint with [ESLint](https://eslint.org/)

```sh
pnpm lint
```

### Update libraries (interactive)

```sh
pnpm update --interactive --latest
```
