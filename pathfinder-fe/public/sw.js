// Service worker "kill switch".
// Pathfinder non usa più un service worker: la cache è lasciata al browser.
// Questo file resta pubblicato solo per disinstallare i worker già registrati
// sui dispositivi: al controllo di aggiornamento il browser scarica questa
// versione, che cancella le cache, si deregistra e ricarica le pagine aperte.
// NON eliminarlo: senza /sw.js nginx risponderebbe con index.html (text/html),
// l'aggiornamento fallirebbe e il vecchio worker resterebbe installato.

self.addEventListener('install', () => {
  self.skipWaiting()
})

self.addEventListener('activate', (event) => {
  event.waitUntil(
    (async () => {
      const cacheNames = await caches.keys()
      await Promise.all(cacheNames.map((name) => caches.delete(name)))
      await self.registration.unregister()
      const clients = await self.clients.matchAll({ type: 'window' })
      clients.forEach((client) => client.navigate(client.url))
    })(),
  )
})
