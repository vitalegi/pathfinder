import { ref, onMounted, onUnmounted } from 'vue'

export function useIsTouchDevice() {
  const isTouch = ref(false)
  let mql: MediaQueryList | null = null

  function update(e: MediaQueryList | MediaQueryListEvent) {
    isTouch.value = e.matches
  }

  onMounted(() => {
    mql = window.matchMedia('(hover: none) and (pointer: coarse)')
    update(mql)
    mql.addEventListener('change', update)
  })

  onUnmounted(() => {
    mql?.removeEventListener('change', update)
  })

  return { isTouch }
}
