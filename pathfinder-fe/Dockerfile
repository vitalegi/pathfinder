# --- STAGE 1: Build dell'applicazione ---
# BUILDPLATFORM: il risultato sono file statici, indipendenti dall'architettura. In CI la build gira sulla
# piattaforma nativa del runner anche quando l'immagine finale e' arm64 (niente emulazione).
FROM --platform=$BUILDPLATFORM node:24-alpine AS builder

# Installa pnpm direttamente con npm (senza corepack)
RUN npm install -g pnpm@12

WORKDIR /app

# Copia i file di definizione dipendenze per sfruttare il caching dei layer
COPY package.json pnpm-lock.yaml pnpm-workspace.yaml ./

# Installa le dipendenze. Il token di GitHub Packages arriva come secret di BuildKit (required: la build si ferma
# subito se manca), resta solo in /root/.npmrc durante l'install e non finisce in nessun layer.
# L'exit code e' quello di pnpm install, non quello del rm finale.
RUN --mount=type=secret,id=github_packages_token,required=true \
    sh -c ' \
      TOKEN=$(cat /run/secrets/github_packages_token); \
      printf "@vitalegi:registry=https://npm.pkg.github.com\n//npm.pkg.github.com/:_authToken=%s\n" "$TOKEN" > /root/.npmrc; \
      pnpm install --frozen-lockfile; rc=$?; \
      rm -f /root/.npmrc; \
      exit $rc \
    '

# Copia il resto del codice sorgente
COPY . .

# Compila il progetto per la produzione (genera la cartella /dist)
RUN pnpm run build

# --- STAGE 2: Serve con Nginx ---
FROM nginx/nginx-unprivileged:1.31-alpine AS runner

# Copia la config con ownership corretta per l'utente non-root
COPY --chown=nginx:nginx nginx.conf /etc/nginx/conf.d/default.conf

# Copia gli asset statici con ownership corretta
COPY --chown=nginx:nginx --from=builder /app/dist /usr/share/nginx/html

# L'immagine gira già come utente "nginx" di default, ma è buona norma esplicitarlo
USER nginx

EXPOSE 8080

CMD ["nginx", "-g", "daemon off;"]