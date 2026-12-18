import Swiper from 'swiper'
import { Zoom } from 'swiper/modules'
import 'swiper/css'
import 'swiper/css/zoom'

/**
 * Swiper del viewer: swipe tra i media, pinch zoom e spostamento della foto ingrandita, doppio tap.
 * Le gesture (anche distinguere uno swipe da un pinch) sono di Swiper: il viewer decide solo quali
 * slide mostrare (precedente, corrente, successiva) e cosa fare quando lo swipe è finito.
 */
export interface MediaSwiper {
  /** Mostra subito la slide indicata, senza animazione né eventi (dopo un cambio di media). */
  show(index: number): void
  slideNext(): void
  slidePrev(): void
  /** Blocca (o sblocca) lo swipe con il dito, ad esempio mentre si trascina la barra di un video. */
  lockSwipe(locked: boolean): void
  destroy(): void
}

/** Ingrandimento massimo con il pinch o il doppio tap. */
const MAX_ZOOM = 4

/**
 * @param onSettled chiamata a fine animazione con l'indice della slide visibile
 */
export function createMediaSwiper(
  el: HTMLElement,
  initialIndex: number,
  onSettled: (index: number) => void,
): MediaSwiper {
  const swiper = new Swiper(el, {
    modules: [Zoom],
    initialSlide: initialIndex,
    spaceBetween: 16,
    zoom: { maxRatio: MAX_ZOOM, toggle: true },
    on: {
      slideChangeTransitionEnd: (s) => onSettled(s.activeIndex),
    },
  })
  return {
    show(index) {
      swiper.update()
      swiper.slideTo(index, 0, false)
    },
    slideNext: () => swiper.slideNext(),
    slidePrev: () => swiper.slidePrev(),
    lockSwipe: (locked) => (swiper.allowTouchMove = !locked),
    destroy: () => swiper.destroy(true, false),
  }
}
