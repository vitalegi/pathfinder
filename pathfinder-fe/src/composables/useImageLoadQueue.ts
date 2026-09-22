// Coda condivisa (stato a livello di modulo, non per-componente) che limita
// quante anteprime possono caricare (fetch + decode) in parallelo.
//
// Senza questo limite, ogni riga montata dal virtual scroller richiede
// subito la sua immagine: durante uno scroll veloce, con viewport +
// overscan, possono partire insieme decine di richieste. Il browser (su
// mobile in particolare) ne mette in coda la maggior parte comunque, ma
// senza ordine legato a cosa l'utente vede davvero ora — e il decode delle
// immagini già arrivate compete comunque per la CPU. Qui invece si concede
// l'accesso a un numero fisso di celle alla volta, in ordine di richiesta.
const MAX_CONCURRENT = 4

let active = 0
const queue: symbol[] = []
const callbacks = new Map<symbol, () => void>()

function promoteNext() {
  while (active < MAX_CONCURRENT && queue.length > 0) {
    const token = queue.shift()!
    const onGranted = callbacks.get(token)
    callbacks.delete(token)
    if (onGranted) {
      active++
      onGranted()
    }
  }
}

/**
 * Richiede uno slot di caricamento. `onGranted` viene chiamata subito se
 * c'è posto libero, altrimenti quando si libera uno slot davanti in coda.
 * Ritorna un token da passare a `releaseLoadSlot` quando l'immagine ha
 * finito di caricare (load/error) oppure quando il componente viene
 * smontato prima che lo slot sia stato concesso (scroll veloce).
 */
export function requestLoadSlot(onGranted: () => void): symbol {
  const token = Symbol()
  if (active < MAX_CONCURRENT) {
    active++
    onGranted()
  } else {
    queue.push(token)
    callbacks.set(token, onGranted)
  }
  return token
}

/** `wasGranted` indica se lo slot era stato concesso (va liberato) oppure
 *  se il token era ancora in coda in attesa (va solo rimosso). */
export function releaseLoadSlot(token: symbol, wasGranted: boolean) {
  if (wasGranted) {
    active--
  } else if (callbacks.has(token)) {
    const idx = queue.indexOf(token)
    if (idx >= 0) queue.splice(idx, 1)
    callbacks.delete(token)
  }
  promoteNext()
}
