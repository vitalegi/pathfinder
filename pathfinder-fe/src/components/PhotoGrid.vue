<template>
  <div class="gallery">
    <div
      v-for="item in items"
      :key="item.mediaId"
      :id="`photo-${item.mediaId}`"
      class="photo-wrapper"
      @pointerdown="onPointerDown(item.mediaId, $event)"
      @pointerup="onPointerUp(item.mediaId, $event)"
      @pointerleave="onPointerLeave"
      @pointercancel="onPointerCancel(item.mediaId, $event)"
    >
      <img
        :src="thumbUrl(item)"
        class="photo"
        :alt="item.filename"
        loading="lazy"
        crossorigin="anonymous"
      />

      <div v-if="item.type === 'VIDEO'" class="play-icon">▶</div>

      <div v-if="selectionMode" class="check" @click.stop="emit('toggleSelection', item.mediaId)">
        {{ selectionIndex(item.mediaId) ?? '○' }}
      </div>
    </div>

    <div ref="sentinel" class="sentinel">
      <Button
        v-if="!loading"
        label="Carica di più"
        style="margin-top: 40px"
        text
        @click="emit('loadMore')"
      />
    </div>
  </div>
</template>

<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import type { MediaSummaryDto } from '@/types/media'
import { pickAsset } from '@/types/media'
import Button from 'primevue/button'

const props = defineProps<{
  items: MediaSummaryDto[]
  selected: string[]
  selectionMode: boolean
  loading: boolean
  hasMore: boolean
}>()

const emit = defineEmits<{
  open: [mediaId: string]
  toggleSelection: [mediaId: string]
  loadMore: []
}>()

function thumbUrl(item: MediaSummaryDto): string {
  return pickAsset(item, ['THUMB_LARGE', 'PREVIEW'])?.url ?? ''
}

function selectionIndex(mediaId: string) {
  const index = props.selected.indexOf(mediaId)
  return index >= 0 ? index + 1 : null
}

// --- Interazione: mouse (desktop) e touch (mobile) hanno regole diverse ---
//
// Desktop: il click sull'anteprima apre SEMPRE il media; la selezione si
// gestisce solo cliccando sul pallino in alto a destra (niente più tasto
// destro, era un'azione duplicata rispetto al pulsante "Seleziona").
//
// Mobile: fuori dalla modalità selezione, tap apre e long-press avvia la
// selezione; una volta in modalità selezione il significato si inverte —
// tap seleziona/deseleziona, long-press apre comunque il media.
let longPressTimer: number | null = null
let longPressTriggered = false
let isTouchInteraction = false

function cancelLongPress() {
  if (longPressTimer) {
    clearTimeout(longPressTimer)
    longPressTimer = null
  }
}

function resetStatus() {
  cancelLongPress()
  isTouchInteraction = false
  longPressTriggered = false
}

function onPointerLeave(event: PointerEvent) {
  if (!event.isPrimary) {
    resetStatus()
    return
  }
  if (!isTouchInteraction) {
    return
  }
  resetStatus()
}

function onPointerDown(mediaId: string, event: PointerEvent) {
  if (!event.isPrimary) {
    resetStatus()
    return
  }
  // on a mouse, not left click ==> reset and ignore
  if (event.pointerType === 'mouse' && event.button !== 0) {
    isTouchInteraction = false
    longPressTriggered = false
    return
  }
  isTouchInteraction = true
  longPressTriggered = false
  longPressTimer = window.setTimeout(() => {
    longPressTriggered = true
    if (props.selectionMode) {
      emit('open', mediaId)
    } else {
      emit('toggleSelection', mediaId)
    }
  }, 500)
}

function onPointerUp(mediaId: string, event: PointerEvent) {
  if (!event.isPrimary) {
    resetStatus()
    return
  }
  if (!isTouchInteraction) {
    return
  }
  cancelLongPress()

  // In entrambi i casi (tap gestito qui, o long-press già scattato sopra)
  // preveniamo il click sintetico che il browser genera dopo touchend, per
  // non eseguire l'azione una seconda volta tramite onClick.
  event.preventDefault()

  if (longPressTriggered) {
    longPressTriggered = false
    return
  }

  if (props.selectionMode) emit('toggleSelection', mediaId)
  else emit('open', mediaId)
}

function onPointerCancel(mediaId: string, event: PointerEvent) {
  if (!event.isPrimary) {
    resetStatus()
    return
  }
  if (!isTouchInteraction) {
    return
  }
  resetStatus()
}

// --- Infinite scroll: IntersectionObserver su un sentinel in fondo alla griglia ---
const sentinel = ref<HTMLElement | null>(null)
let observer: IntersectionObserver | null = null

function setupObserver() {
  observer?.disconnect()
  if (!sentinel.value) return

  observer = new IntersectionObserver(
    (entries) => {
      if (entries[0]?.isIntersecting && props.hasMore && !props.loading) {
        emit('loadMore')
      }
    },
    { rootMargin: '200px' }, // trigger un po' prima di raggiungere il fondo
  )
  observer.observe(sentinel.value)
}

onMounted(setupObserver)
onBeforeUnmount(() => observer?.disconnect())
watch(sentinel, setupObserver)
</script>

<style scoped>
.gallery {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  grid-auto-rows: 1fr;
  gap: 4px;
}

.photo-wrapper {
  position: relative;
}

.photo {
  width: 100%;
  aspect-ratio: 1;
  object-fit: cover;
  display: block;
  background: #e5e7eb;

  /* Blocca il popup/anteprima di iOS Safari */
  -webkit-touch-callout: none;

  /* Evita che l'immagine venga evidenziata/selezionata */
  -webkit-user-select: none;
  user-select: none;

  /* Impedisce il drag&drop nativo dell'immagine */
  -webkit-user-drag: none;
}

.play-icon {
  position: absolute;
  top: 50%;
  left: 50%;
  transform: translate(-50%, -50%);
  color: white;
  font-size: 1.5rem;
  text-shadow: 0 0 6px rgba(0, 0, 0, 0.6);
  pointer-events: none;
}

.check {
  position: absolute;
  top: 8px;
  right: 8px;
  width: 28px;
  height: 28px;
  border-radius: 50%;
  background: white;
  display: flex;
  justify-content: center;
  align-items: center;
  font-weight: bold;
  cursor: pointer;
}

.sentinel {
  grid-column: 1 / -1;
}

.loading {
  grid-column: 1 / -1;
  text-align: center;
  padding: 1rem;
  color: #6b7280;
}
</style>
