/** Tenendo premuto un segnaposto per questo tempo si aprono i suoi media. */
export const LONG_PRESS_MS = 500
/** Due click entro questo tempo sono un doppio click (con il mouse il click singolo aspetta). */
export const DOUBLE_CLICK_MS = 250
/** Oltre questo spostamento il dito sta trascinando la mappa, non toccando il segnaposto. */
const MOVE_TOLERANCE_PX = 10

export interface MarkerGestureHandlers {
  /** Tap o click singolo */
  onTap: () => void
  /** Pressione prolungata o doppio click */
  onOpen: () => void
}

/**
 * Gesti su un segnaposto della mappa. Touch: tap, oppure pressione prolungata. Mouse: click singolo (dopo il tempo
 * del doppio click), oppure doppio click. Il doppio click non arriva alla mappa, che altrimenti zoomerebbe.
 */
export function attachMarkerGestures(el: HTMLElement, handlers: MarkerGestureHandlers) {
  let pressTimer: ReturnType<typeof setTimeout> | null = null
  let clickTimer: ReturnType<typeof setTimeout> | null = null
  let held = false
  let start: { x: number; y: number } | null = null

  const cancelPress = () => {
    if (pressTimer) clearTimeout(pressTimer)
    pressTimer = null
    start = null
  }

  el.addEventListener('pointerdown', (event: Event) => {
    const e = event as PointerEvent
    if (e.pointerType === 'mouse') return
    // Senza, dopo il tocco il browser manda anche mousedown/mouseup: MapLibre li prende per un'interazione
    // dell'utente e ferma subito lo zoom appena avviato dal tap
    e.preventDefault()
    held = false
    start = { x: e.clientX, y: e.clientY }
    pressTimer = setTimeout(() => {
      pressTimer = null
      held = true
      handlers.onOpen()
    }, LONG_PRESS_MS)
  })

  el.addEventListener('pointermove', (event: Event) => {
    const e = event as PointerEvent
    if (!start) return
    if (Math.hypot(e.clientX - start.x, e.clientY - start.y) > MOVE_TOLERANCE_PX) cancelPress()
  })

  el.addEventListener('pointercancel', cancelPress)

  el.addEventListener('pointerup', (event: Event) => {
    const e = event as PointerEvent
    if (e.pointerType === 'mouse') {
      if (clickTimer) {
        clearTimeout(clickTimer)
        clickTimer = null
        handlers.onOpen()
      } else {
        clickTimer = setTimeout(() => {
          clickTimer = null
          handlers.onTap()
        }, DOUBLE_CLICK_MS)
      }
      return
    }
    if (pressTimer) {
      cancelPress()
      handlers.onTap()
    } else if (held) {
      held = false
    }
  })

  el.addEventListener('dblclick', (e) => {
    e.preventDefault()
    e.stopPropagation()
  })
}
