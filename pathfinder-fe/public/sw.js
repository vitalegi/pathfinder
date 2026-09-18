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

// IMPORTANTE: incrementare ad ogni deploy che tocca questo file (o anche solo
// per forzare un aggiornamento). Il browser aggiorna il service worker
// registrato SOLO se il contenuto byte-a-byte di sw.js è diverso da quello
// già installato: skipWaiting/clients.claim non bastano se il file resta
// identico, perché in quel caso l'update non viene nemmeno rilevato.
const CACHE_VERSION = 'v4'
const PREVIEW_CACHE = `pathfinder-preview-${CACHE_VERSION}`
const FULL_CACHE = `pathfinder-full-${CACHE_VERSION}`

const PREVIEW_LIMIT_BYTES = 30 * 1024 * 1024 // 30MB
const FULL_LIMIT_BYTES = 100 * 1024 * 1024 // 100MB

const CURRENT_CACHES = new Set([PREVIEW_CACHE, FULL_CACHE])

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
      await self.clients.claim()
    })(),
  )
})

/**
 * Determina a quale cache appartiene la richiesta, in base al path.
 * Ritorna null se la richiesta non è un asset media da cachare.
 */
function resolveCacheName(url) {
  if (url.pathname.startsWith('/preview/')) return PREVIEW_CACHE
  if (url.pathname.startsWith('/thumb-small/')) return PREVIEW_CACHE
  if (url.pathname.startsWith('/thumb-large/')) return PREVIEW_CACHE
  if (url.pathname.startsWith('/original/')) return FULL_CACHE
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

async function responseSizeBytes(response) {
  const contentLength = response.headers.get('content-length')
  if (contentLength) return parseInt(contentLength, 10)
  // fallback: leggere il blob se manca content-length (raro per asset S3)
  const clone = response.clone()
  const blob = await clone.blob()
  return blob.size
}

/**
 * Rimuove le entry più vecchie (LRU) finché la cache non torna sotto il limite.
 * L'ordine di iterazione di cache.keys() riflette l'ordine di inserimento;
 * ad ogni hit spostiamo l'entry in fondo (touch) per simulare recency.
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
    // hit: fire-and-forget touch per aggiornare la recency, risposta immediata
    void touch(cache, key, cached.clone())
    return cached
  }

  const networkResponse = await fetch(event.request)
  if (networkResponse.ok) {
    await cache.put(key, networkResponse.clone())
    void trimCache(cacheName)
  }
  return networkResponse
}

self.addEventListener('fetch', (event) => {
  const url = new URL(event.request.url)
  const cacheName = resolveCacheName(url)

  if (!cacheName || event.request.method !== 'GET') {
    return // richiesta non gestita dal SW, passa alla rete normalmente
  }

  event.respondWith(handleMediaRequest(event, cacheName).catch(() => fetch(event.request)))
})
