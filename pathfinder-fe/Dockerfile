# --- STAGE 1: Build dell'applicazione ---
FROM node:lts-alpine AS builder

# Abilita pnpm tramite corepack
RUN corepack enable && corepack prepare pnpm@latest --activate

WORKDIR /app

# Copia i file di definizione dipendenze per sfruttare il caching dei layer
COPY package.json pnpm-lock.yaml ./

# Installa le dipendenze
RUN pnpm install

# Copia il resto del codice sorgente
COPY . .

# Compila il progetto per la produzione (genera la cartella /dist)
RUN pnpm run build

# --- STAGE 2: Serve con Nginx ---
FROM nginxinc/nginx-unprivileged:1.31-alpine AS runner

# Copia la config con ownership corretta per l'utente non-root
COPY --chown=nginx:nginx nginx.conf /etc/nginx/conf.d/default.conf

# Copia gli asset statici con ownership corretta
COPY --chown=nginx:nginx --from=builder /app/dist /usr/share/nginx/html

# L'immagine gira già come utente "nginx" di default, ma è buona norma esplicitarlo
USER nginx

EXPOSE 8080

CMD ["nginx", "-g", "daemon off;"]