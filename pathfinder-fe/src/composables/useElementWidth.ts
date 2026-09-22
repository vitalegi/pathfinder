import { onBeforeUnmount, onMounted, ref, watch, type Ref } from 'vue'

// Osserva la larghezza di un elemento e la tiene aggiornata in un ref.
// Serve a PhotoGrid per ricalcolare il numero di colonne quando cambia
// la larghezza del contenitore (rotazione schermo, resize finestra,
// apertura/chiusura di un pannello laterale, ecc.).
export function useElementWidth(target: Ref<HTMLElement | null>): Ref<number> {
  const width = ref(0)
  let observer: ResizeObserver | null = null

  function setup() {
    observer?.disconnect()
    if (!target.value) return

    width.value = target.value.clientWidth
    observer = new ResizeObserver((entries) => {
      const entry = entries[0]
      if (entry) width.value = entry.contentRect.width
    })
    observer.observe(target.value)
  }

  onMounted(setup)
  onBeforeUnmount(() => observer?.disconnect())
  watch(target, setup)

  return width
}
