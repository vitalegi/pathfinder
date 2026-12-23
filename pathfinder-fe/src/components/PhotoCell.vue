<template>
  <div
    class="photo-wrapper"
    :class="{ used: dimUsed && showInteresting && inPost }"
    :id="`photo-${item.mediaId}`"
    @pointerdown="onPointerDown"
    @pointerup="onPointerUp"
    @pointerleave="onPointerLeave"
    @pointercancel="onPointerCancel"
  >
    <img
      v-if="canLoad"
      :src="thumbUrl"
      class="photo"
      :alt="item.filename"
      @load="onSettled"
      @error="onSettled"
    />
    <div v-else class="photo photo--placeholder" aria-hidden="true" />

    <div v-if="item.kind === 'VIDEO'" class="play-icon">▶</div>
    <UIcon
      v-if="showInteresting && item.interesting"
      name="i-lucide-star"
      class="interesting-badge"
      data-test="interesting-badge"
      aria-label="Interessante"
    />
    <UIcon
      v-if="showInteresting && published"
      name="i-lucide-send"
      class="published-badge"
      data-test="published-badge"
      aria-label="Pubblicato"
    />
    <UIcon
      v-else-if="showInteresting && inPost"
      name="i-lucide-gallery-horizontal-end"
      class="published-badge"
      data-test="in-post-badge"
      aria-label="In un post"
    />
    <UButton
      v-if="selectionMode && selectionIndex"
      color="primary"
      variant="outline"
      class="check"
      @click="emit('toggleSelection', item.mediaId)"
    >
      {{ selectionIndex ?? '' }}
    </UButton>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import type { MediaSummaryDto } from '@/types/media'
import { pickAsset } from '@/types/media'
import { releaseLoadSlot, requestLoadSlot } from '@/composables/useImageLoadQueue'
import { useSessionStore } from '@/stores/session'

const props = defineProps<{
  item: MediaSummaryDto
  selectionMode: boolean
  isSelected: boolean
  selectionIndex: number | null
  /** Sezione "Social": i media già in un post sono attenuati, così risaltano quelli ancora da usare */
  dimUsed?: boolean
}>()

const emit = defineEmits<{
  open: [mediaId: string]
  toggleSelection: [mediaId: string]
}>()

// Il segno "interessante" serve solo a chi gestisce i contenuti social
const session = useSessionStore()
const showInteresting = computed(() => session.can('MANAGE_SOCIAL'))
const inPost = computed(() => (props.item.posts ?? []).length > 0)
const published = computed(() => (props.item.posts ?? []).some((p) => p.status === 'PUBLISHED'))

const thumbUrl = computed(() => pickAsset(props.item, ['THUMB_LARGE', 'PREVIEW'])?.url ?? '')

// --- Limite di caricamenti in parallelo ---
// La cella non monta l'<img> finché non riceve uno slot dalla coda
// condivisa: il montaggio da parte del virtual scroller (viewport +
// overscan) può già avvenire per più celle insieme, ma il fetch/decode
// dell'immagine vera e propria parte solo per un numero limitato alla
// volta. Sostituisce `loading="lazy"`, ormai ridondante: il virtual
// scroller già non monta le celle lontane dal viewport, quindi il
// controllo di "quanto è vicino" non serve più — qui si controlla invece
// "quanti caricamenti sono attivi ora".
const canLoad = ref(false)
let loadToken: symbol | null = null
let slotGranted = false

function releaseSlotIfHeld() {
  if (loadToken) {
    releaseLoadSlot(loadToken, slotGranted)
    loadToken = null
    slotGranted = false
  }
}

function onSettled() {
  releaseSlotIfHeld()
}

onMounted(() => {
  loadToken = requestLoadSlot(() => {
    slotGranted = true
    canLoad.value = true
  })
})

onBeforeUnmount(releaseSlotIfHeld)

// --- Interazione: mouse (desktop) e touch (mobile) hanno regole diverse ---
// Logica invariata rispetto a prima, solo spostata dal componente griglia
// al singolo componente cella: qui riguarda un solo item, non serve più
// distinguere quale mediaId ha generato l'evento.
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

function onPointerDown(event: PointerEvent) {
  if (!event.isPrimary) {
    resetStatus()
    return
  }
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
      emit('open', props.item.mediaId)
    } else {
      emit('toggleSelection', props.item.mediaId)
    }
  }, 500)
}

function onPointerUp(event: PointerEvent) {
  if (!event.isPrimary) {
    resetStatus()
    return
  }
  if (!isTouchInteraction) {
    return
  }
  cancelLongPress()

  event.preventDefault()

  if (longPressTriggered) {
    longPressTriggered = false
    return
  }

  if (props.selectionMode) emit('toggleSelection', props.item.mediaId)
  else emit('open', props.item.mediaId)
}

function onPointerCancel(event: PointerEvent) {
  if (!event.isPrimary) {
    resetStatus()
    return
  }
  if (!isTouchInteraction) {
    return
  }
  resetStatus()
}
</script>

<style scoped>
.photo-wrapper {
  position: relative;
}

.photo {
  width: 100%;
  height: 100%;
  aspect-ratio: 1;
  object-fit: cover;
  display: block;
  background: var(--ui-bg-elevated);

  -webkit-touch-callout: none;
  -webkit-user-select: none;
  user-select: none;
  -webkit-user-drag: none;
}

.check {
  position: absolute;
  background-color: var(--ui-bg);
  top: 6px;
  right: 6px;
  border-radius: 50%;
  width: 26px;
  height: 26px;
  padding: 0;
  justify-content: center;
}

.play-icon {
  position: absolute;
  top: 50%;
  left: 50%;
  transform: translate(-50%, -50%);
  /* sopra la miniatura, non sul fondo della pagina: bianco con ombra in entrambi i temi */
  color: white;
  font-size: 1.5rem;
  text-shadow: 0 0 6px rgba(0, 0, 0, 0.6);
  pointer-events: none;
  -webkit-user-select: none;
  user-select: none;
}

/* Media "interessante": stella piena in basso a sinistra, bianca con ombra come l'icona play (sta sopra la foto) */
.interesting-badge {
  position: absolute;
  left: 6px;
  bottom: 6px;
  width: 18px;
  height: 18px;
  color: white;
  filter: drop-shadow(0 0 3px rgba(0, 0, 0, 0.7));
  pointer-events: none;
}

/* Già in un post (attenuato solo nella sezione Social); i badge restano pieni */
.used .photo {
  opacity: 0.4;
}

/* In un post (carosello) o già pubblicato (aereo di carta): accanto alla stella */
.published-badge {
  position: absolute;
  left: 28px;
  bottom: 6px;
  width: 16px;
  height: 16px;
  color: white;
  filter: drop-shadow(0 0 3px rgba(0, 0, 0, 0.7));
  pointer-events: none;
}

.interesting-badge :deep(path),
.interesting-badge path {
  fill: currentColor;
}
</style>
