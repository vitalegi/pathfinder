<template>
  <div class="viewer">
    <div class="stage" @touchstart="onTouchStart" @touchend="onTouchEnd">
      <video
        v-if="media.kind === 'VIDEO'"
        :src="assetUrl('video')"
        class="media"
        controls
        autoplay
        playsinline
        @play="videoPlaying = true"
        @pause="videoPlaying = false"
        @ended="videoPlaying = false"
      ></video>
      <img v-else :src="assetUrl('photo')" class="media" :alt="media.filename" />

      <div class="actions">
        <UButton
          class="round info"
          :class="{ active: infoMode !== 'none' }"
          color="neutral"
          variant="soft"
          :aria-pressed="infoMode !== 'none'"
          :aria-label="infoMode === 'none' ? 'Mostra informazioni' : 'Nascondi informazioni'"
          @click="toggleInfo"
        >
          <!-- "i" senza cerchio: pi-info-circle a questa dimensione ha un tratto troppo sottile -->
          <svg class="info-icon" viewBox="0 0 24 24" aria-hidden="true">
            <circle cx="12" cy="4" r="2.5" fill="currentColor" />
            <path
              d="M8.5 9.5h4v11M8 20.5h8"
              fill="none"
              stroke="currentColor"
              stroke-width="2.8"
              stroke-linecap="round"
              stroke-linejoin="round"
            />
          </svg>
        </UButton>
        <UButton
          v-if="selectionMode"
          class="round check"
          color="neutral"
          variant="soft"
          :aria-label="selectionIndex ? `Selezionato (${selectionIndex})` : 'Seleziona'"
          @click="emit('toggleSelection')"
        >
          {{ selectionIndex ?? '' }}
        </UButton>
        <UButton
          v-else
          class="round download"
          color="neutral"
          variant="soft"
          icon="i-lucide-download"
          aria-label="Scarica"
          @click="emit('download')"
        />
        <UButton
          class="round close"
          color="neutral"
          variant="soft"
          icon="i-lucide-x"
          aria-label="Chiudi"
          @click="emit('close')"
        />
      </div>

      <UButton
        v-if="!isTouch && hasPrev"
        class="nav prev"
        color="neutral"
        variant="outline"
        icon="i-lucide-chevron-left"
        aria-label="Precedente"
        @click="emit('prev')"
      />
      <UButton
        v-if="!isTouch && hasNext"
        class="nav next"
        color="neutral"
        variant="outline"
        icon="i-lucide-chevron-right"
        aria-label="Successivo"
        @click="emit('next')"
      />

      <p
        v-if="infoMode === 'none' && !videoPlaying"
        class="summary-line"
        :class="{ video: media.kind === 'VIDEO' }"
      >
        {{ summary }}
      </p>

      <MediaInfoGlass
        v-if="!isWide && infoMode === 'summary'"
        :media="media"
        :tags="resolvedTags"
        @show-all="infoMode = 'all'"
      />

      <div
        v-if="!isWide && infoMode === 'all'"
        class="overlay-all"
        aria-label="Tutte le informazioni"
      >
        <div class="overlay-scroll">
          <MediaInfoDetails :media="media" :tags="resolvedTags" />
        </div>
      </div>
    </div>

    <aside
      v-if="isWide && infoMode !== 'none'"
      class="side-panel"
      aria-label="Informazioni sul media"
    >
      <MediaInfoDetails :media="media" :tags="resolvedTags" />
    </aside>
  </div>
</template>

<script setup lang="ts">
import type { MediaSummaryDto } from '@/types/media'
import { pickAsset } from '@/types/media'
import { useIsTouchDevice } from '@/composables/useIsTouchDevice'
import { useMediaQuery } from '@/composables/useMediaQuery'
import { useTagsStore } from '@/stores/tags'
import { resolveTags, summaryLine } from '@/utils/mediaInfo'
import MediaInfoGlass from '@/components/MediaInfoGlass.vue'
import MediaInfoDetails from '@/components/MediaInfoDetails.vue'
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'

/**
 * none:    solo la riga minima (data · album)
 * summary: scheda glass (solo mobile; su desktop si passa direttamente al pannello)
 * all:     tutti i dettagli (overlay scorrevole su mobile, barra laterale su desktop)
 * Lo stato resta aperto passando al media successivo/precedente.
 */
type InfoMode = 'none' | 'summary' | 'all'

const props = defineProps<{
  media: MediaSummaryDto
  selected: string[]
  /** In selezione il pulsante in alto seleziona il media, altrimenti lo scarica */
  selectionMode: boolean
  hasPrev: boolean
  hasNext: boolean
}>()

const emit = defineEmits<{
  close: []
  prev: []
  next: []
  toggleSelection: []
  download: []
}>()

const { isTouch } = useIsTouchDevice()
const isWide = useMediaQuery('(min-width: 900px)')
const tagsStore = useTagsStore()

const infoMode = ref<InfoMode>('none')
// Mentre un video è in riproduzione la riga minima (data · album) è nascosta; torna in pausa o alla fine
const videoPlaying = ref(false)
watch(
  () => props.media.mediaId,
  () => (videoPlaying.value = false),
)

const resolvedTags = computed(() => resolveTags(props.media, tagsStore.tagIndex))
const summary = computed(() => summaryLine(props.media, resolvedTags.value))

const selectionIndex = computed(() => {
  const index = props.selected.indexOf(props.media.mediaId)
  return index >= 0 ? index + 1 : null
})

function toggleInfo() {
  if (infoMode.value !== 'none') infoMode.value = 'none'
  else infoMode.value = isWide.value ? 'all' : 'summary'
}

function assetUrl(kind: 'photo' | 'video'): string {
  return kind === 'photo'
    ? (pickAsset(props.media, ['PREVIEW', 'ORIGINAL', 'THUMB_LARGE'])?.url ?? '')
    : (pickAsset(props.media, ['PREVIEW', 'ORIGINAL'])?.url ?? '')
}

function onKeydown(event: KeyboardEvent) {
  const target = event.target as HTMLElement | null
  if (
    target &&
    (target.isContentEditable || ['INPUT', 'TEXTAREA', 'SELECT'].includes(target.tagName))
  )
    return
  if (event.key === 'i' || event.key === 'I') {
    toggleInfo()
  } else if (event.key === 'Escape' && infoMode.value !== 'none') {
    infoMode.value = 'none'
    event.stopPropagation()
  }
}

onMounted(() => {
  void tagsStore.fetchTags()
  window.addEventListener('keydown', onKeydown)
})

onUnmounted(() => {
  window.removeEventListener('keydown', onKeydown)
})

function onTouchStart(event: TouchEvent) {
  touchStartX = event.touches[0]?.clientX ?? null
}

function onTouchEnd(event: TouchEvent) {
  if (touchStartX === null) return
  const endX = event.changedTouches[0]?.clientX ?? touchStartX
  const delta = endX - touchStartX
  touchStartX = null

  const SWIPE_THRESHOLD = 50
  if (delta > SWIPE_THRESHOLD && props.hasPrev) emit('prev')
  else if (delta < -SWIPE_THRESHOLD && props.hasNext) emit('next')
}

let touchStartX: number | null = null
</script>

<style scoped>
.viewer {
  position: fixed;
  inset: 0;
  background: var(--ui-bg);
  z-index: 500;
  display: flex;
}

.stage {
  position: relative;
  flex: 1 1 auto;
  min-width: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  overflow: hidden;
}

.media {
  max-width: 100%;
  max-height: 100%;
  display: block;
}

.actions {
  position: absolute;
  top: calc(env(safe-area-inset-top) + 16px);
  right: 16px;
  display: flex;
  gap: 10px;
  z-index: 20;
}

.round {
  width: 40px;
  height: 40px;
  border-radius: 50%;
  padding: 0;
  justify-content: center;
}

.close,
.download,
.check {
  border: none;
}

.close :deep(svg),
.download :deep(svg) {
  width: 22px;
  height: 22px;
}

.info {
  border: none;
  font-size: 20px;
}

.info-icon {
  width: 18px;
  height: 18px;
}

.actions .info.active {
  background: var(--ui-bg-inverted);
  border-color: var(--ui-bg-inverted);
  color: var(--ui-text-inverted);
  box-shadow: 0 0 0 3px var(--ui-primary);
}

.check {
  font-size: 19px;
  font-weight: 600;
}

/* Frecce: trasparenti con il bordo del tema (la variante outline di Nuxt UI ha lo sfondo pieno). */
.nav {
  background: transparent;
  color: var(--ui-text-highlighted);
  box-shadow: inset 0 0 0 1px var(--ui-border-accented);
}

.nav {
  position: absolute;
  top: 50%;
  transform: translateY(-50%);
  width: 44px;
  height: 44px;
  border-radius: 50%;
  padding: 0;
  justify-content: center;
  z-index: 5;
}

.nav :deep(svg) {
  width: 32px;
  height: 32px;
}

.prev {
  left: 16px;
}

.next {
  right: 16px;
}

.summary-line {
  position: absolute;
  left: 16px;
  right: 16px;
  bottom: calc(env(safe-area-inset-bottom) + 20px);
  margin: 0;
  text-align: center;
  color: var(--ui-text-highlighted);
  opacity: 0.7;
  font-size: 14px;
  font-weight: 500;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  /* alone del colore di fondo: leggibile anche quando la riga passa sopra la foto */
  text-shadow: 0 0 4px var(--ui-bg);
  pointer-events: none;
  z-index: 5;
}

/* I controlli nativi del video occupano il fondo: la riga sale sopra di loro. */
.summary-line.video {
  bottom: calc(env(safe-area-inset-bottom) + 72px);
}

.overlay-all {
  position: absolute;
  inset: 0;
  background: color-mix(in oklab, var(--ui-bg) 85%, transparent);
  backdrop-filter: blur(6px);
  -webkit-backdrop-filter: blur(6px);
  z-index: 10;
}

/* Scorre sotto una fascia libera, così il testo non passa dietro ai pulsanti in alto */
.overlay-scroll {
  position: absolute;
  top: calc(env(safe-area-inset-top) + 68px);
  left: 0;
  right: 0;
  bottom: 0;
  padding: 8px 24px calc(env(safe-area-inset-bottom) + 40px);
  overflow-y: auto;
  overscroll-behavior: contain;
}

.side-panel {
  flex: 0 0 380px;
  background: var(--ui-bg-muted);
  border-left: 1px solid var(--ui-border);
  padding: 72px 24px 24px;
  box-sizing: border-box;
  overflow-y: auto;
}
</style>
