// Service worker per Pathfinder: cache degli asset media (URL S3 presigned).
//
// Gli URL presigned cambiano solo nella query string (firma/scadenza), mai
// nel path — quindi il matching in cache ignora sempre la query string
// (ignoreSearch: true) e la chiave logica è il path "pulito" dell'asset.
//
// Due cache separate, coerenti con le policy decise:
// - "preview": /preview/{hash}.jpg — limite 10MB, tante entry piccole
// - "full": /original/{hash}.{ext} — limite 100MB, poche entry grandi (foto/video)
// Eviction: LRU per entrambe, basata sull'ordine di accesso più recente.
//
// TTL: ogni entry ha vita massima TTL_MS (attualmente 2 minuti). Allo scadere
// va considerata assente e rimossa, indipendentemente dallo spazio occupato.
// Valore volutamente basso in questa fase, da allungare quando lo stack sarà
// stabilizzato. Il TTL è un filtro "duro" applicato prima dell'eviction LRU:
// una entry scaduta è invisibile a prescindere dallo spazio libero.

// IMPORTANTE: incrementare ad ogni deploy che tocca questo file (o anche solo
// per forzare un aggiornamento). Il browser aggiorna il service worker
// registrato SOLO se il contenuto byte-a-byte di sw.js è diverso da quello
// già installato: skipWaiting/clients.claim non bastano se il file resta
// identico, perché in quel caso l'update non viene nemmeno rilevato.
const CACHE_VERSION = 'v6'
const PREVIEW_CACHE = `pathfinder-preview-${CACHE_VERSION}`
const FULL_CACHE = `pathfinder-full-${CACHE_VERSION}`

const S3_HOSTNAME_SUFFIX = '.s3.eu-south-1.amazonaws.com'

const PREVIEW_LIMIT_BYTES = 2 * 1024 * 1024 * 1024 // 2GB
const FULL_LIMIT_BYTES = 100 * 1024 * 1024 // 100MB

const TTL_MS = 7 * 24 * 60 * 60 * 1000 // 7 giorni
const CACHED_AT_HEADER = 'sw-cached-at'

const CURRENT_CACHES = new Set([PREVIEW_CACHE, FULL_CACHE])

function log(...args) {
  console.debug(...args) // resta comunque utile se la console del SW funziona
  self.clients.matchAll().then((clients) => {
    clients.forEach((client) => client.postMessage({ type: 'sw-log', args }))
  })
}

self.addEventListener('install', (event) => {
  self.skipWaiting()
})

self.addEventListener('activate', (event) => {
  event.waitUntil(
    (async () => {
      const names = await caches.keys()
      await Promise.all(
        names
          .filter((name) => name.startsWith('pathfinder-') && !CURRENT_CACHES.has(name))
          .map((name) => caches.delete(name)),
      )
      await Promise.all([purgeExpired(PREVIEW_CACHE), purgeExpired(FULL_CACHE)])
      await self.clients.claim()
    })(),
  )
})

/**
 * Determina a quale cache appartiene la richiesta, in base al path.
 * Ritorna null se la richiesta non è un asset media da cachare.
 */
function resolveCacheName(url) {
  if (url.pathname.includes('/preview/')) return PREVIEW_CACHE
  if (url.pathname.includes('/thumb_small/')) return PREVIEW_CACHE
  if (url.pathname.includes('/thumb_large/')) return PREVIEW_CACHE
  if (url.pathname.includes('/original/')) return FULL_CACHE
  return null
}

function limitForCache(cacheName) {
  return cacheName === PREVIEW_CACHE ? PREVIEW_LIMIT_BYTES : FULL_LIMIT_BYTES
}

/**
 * Chiave di cache "pulita": stesso path, nessuna query string.
 * Così due presigned URL diversi per lo stesso asset condividono la stessa entry.
 */
function cacheKeyFor(url) {
  return new Request(url.origin + url.pathname)
}

function cacheKeyStringify(key) {
  return JSON.stringify({ url: key.url })
}

async function responseSizeBytes(response) {
  const contentLength = response.headers.get('content-length')
  if (contentLength) return parseInt(contentLength, 10)
  // fallback: leggere il blob se manca content-length (raro per asset S3)
  const clone = response.clone()
  const blob = await clone.blob()
  return blob.size
}

/**
 * Clona la response aggiungendo l'header interno con il timestamp di
 * inserimento, necessario per calcolare la scadenza TTL in lettura
 * (il Cache API non tiene traccia nativamente di quando una entry è stata
 * scritta).
 */
async function withCachedAt(response) {
  const blob = await response.clone().blob()
  const headers = new Headers(response.headers)
  headers.set(CACHED_AT_HEADER, Date.now().toString())
  return new Response(blob, {
    status: response.status,
    statusText: response.statusText,
    headers,
  })
}

function cachedAt(response) {
  const raw = response.headers.get(CACHED_AT_HEADER)
  return raw ? parseInt(raw, 10) : 0
}

function isExpired(response) {
  return Date.now() - cachedAt(response) > TTL_MS
}

/**
 * Rimuove da una cache tutte le entry con TTL scaduto, a prescindere
 * dallo spazio occupato. Va eseguita sia opportunisticamente ad ogni
 * fetch sia su 'activate'.
 */
async function purgeExpired(cacheName) {
  const cache = await caches.open(cacheName)
  const keys = await cache.keys()
  await Promise.all(
    keys.map(async (request) => {
      const response = await cache.match(request)
      if (response && isExpired(response)) {
        await cache.delete(request)
      }
    }),
  )
}

/**
 * Rimuove le entry più vecchie (LRU) finché la cache non torna sotto il limite.
 * L'ordine di iterazione di cache.keys() riflette l'ordine di inserimento;
 * ad ogni hit spostiamo l'entry in fondo (touch) per simulare recency.
 * Si applica solo a entry non scadute: quelle scadute le toglie già purgeExpired.
 */
async function trimCache(cacheName) {
  const limit = limitForCache(cacheName)
  const cache = await caches.open(cacheName)
  const keys = await cache.keys()

  let total = 0
  const sized = []
  for (const request of keys) {
    const response = await cache.match(request)
    if (!response) continue
    const size = await responseSizeBytes(response)
    sized.push({ request, size })
    total += size
  }

  let i = 0
  while (total > limit && i < sized.length) {
    await cache.delete(sized[i].request)
    total -= sized[i].size
    i++
  }
}

/** "Touch" di un'entry: la ri-mette in cache per spostarla in fondo (più recente). */
async function touch(cache, request, response) {
  await cache.delete(request)
  await cache.put(request, response)
}

async function handleMediaRequest(event, cacheName) {
  const url = new URL(event.request.url)
  const cache = await caches.open(cacheName)
  const key = cacheKeyFor(url)

  const cached = await cache.match(key, { ignoreSearch: true })
  if (cached) {
    if (isExpired(cached)) {
      log('TTL scaduto per ' + cacheKeyStringify(key))
      await cache.delete(key)
    } else {
      log('HIT per ' + cacheKeyStringify(key))
      // hit valido: fire-and-forget touch per aggiornare la recency, risposta immediata
      void touch(cache, key, cached.clone())
      return cached
    }
  }
  log('MISS per ' + cacheKeyStringify(key))
  const networkResponse = await fetch(event.request)
  if (networkResponse.ok) {
    const withMeta = await withCachedAt(networkResponse.clone())
    await cache.put(key, withMeta)
    void trimCache(cacheName)
  }
  return networkResponse
}

self.addEventListener('fetch', (event) => {
  const url = new URL(event.request.url)
  if (!url.hostname.endsWith(S3_HOSTNAME_SUFFIX)) {
    return
  }

  const cacheName = resolveCacheName(url)
  log('url: ' + url + ' cacheName: ' + cacheName)

  if (!cacheName || event.request.method !== 'GET') {
    return // richiesta non gestita dal SW, passa alla rete normalmente
  }

  event.respondWith(handleMediaRequest(event, cacheName).catch(() => fetch(event.request)))

  // Pulizia opportunistica delle entry scadute, senza bloccare la risposta.
  event.waitUntil(purgeExpired(cacheName))
})
