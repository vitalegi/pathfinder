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
FROM nginx:alpine AS runner

# Copia la configurazione personalizzata di Nginx per il routing Vue
COPY nginx.conf /etc/nginx/conf.d/default.conf

# Copia gli asset statici compilati dallo stage builder
COPY --from=builder /app/dist /usr/share/nginx/html

EXPOSE 80

CMD ["nginx", "-g", "daemon off;"]