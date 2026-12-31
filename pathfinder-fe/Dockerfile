# --- STAGE 1: Build dell'applicazione ---
# BUILDPLATFORM: il risultato sono file statici, indipendenti dall'architettura. In CI la build gira sulla
# piattaforma nativa del runner anche quando l'immagine finale e' arm64 (niente emulazione).
FROM --platform=$BUILDPLATFORM node:26-alpine AS builder

# Installa pnpm direttamente con npm (senza corepack)
RUN npm install -g pnpm@12.31.0

WORKDIR /app

# Copia i file di definizione dipendenze per sfruttare il caching dei layer
COPY package.json pnpm-lock.yaml pnpm-workspace.yaml ./

# Installa le dipendenze (i pacchetti @vitalegi vengono da npmjs.com: nessun token)
RUN pnpm install --frozen-lockfile

# Copia il resto del codice sorgente
COPY . .

# Compila il progetto per la produzione (genera la cartella /dist)
RUN pnpm run build

# --- STAGE 2: Serve con Nginx ---
FROM nginx/nginx-unprivileged:1.31-alpine AS runner

# Template: l'immagine lo compila all'avvio con envsubst (solo le variabili definite, quindi $uri resta com'e')
COPY --chown=nginx:nginx nginx.conf.template /etc/nginx/templates/default.conf.template

# Copia gli asset statici con ownership corretta
COPY --chown=nginx:nginx --from=builder /app/dist /usr/share/nginx/html

# L'immagine gira già come utente "nginx" di default, ma è buona norma esplicitarlo
USER nginx

EXPOSE 8080

CMD ["nginx", "-g", "daemon off;"]