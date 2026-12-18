<template>
  <div class="viewer">
    <div class="stage">
      <!-- Swiper: precedente, corrente e successivo; gesture e zoom sono suoi (utils/mediaSwiper) -->
      <div ref="swiperEl" class="swiper">
        <div class="swiper-wrapper">
          <div
            v-for="slide in slides"
            :key="slide.mediaId"
            class="swiper-slide"
            :data-media-id="slide.mediaId"
          >
            <video
              v-if="slide.kind === 'VIDEO' && slide.mediaId === media.mediaId"
              :src="videoUrl(slide)"
              class="media"
              controls
              autoplay
              playsinline
              @play="videoPlaying = true"
              @pause="videoPlaying = false"
              @ended="videoPlaying = false"
            ></video>
            <!-- video accanto: solo l'anteprima, così non parte in sottofondo -->
            <img
              v-else-if="slide.kind === 'VIDEO'"
              :src="posterUrl(slide)"
              class="media"
              :alt="slide.filename"
            />
            <div v-else class="swiper-zoom-container">
              <img :src="photoUrl(slide)" class="media" :alt="slide.filename" />
            </div>
          </div>
        </div>
      </div>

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
        @click="mediaSwiper?.slidePrev()"
      />
      <UButton
        v-if="!isTouch && hasNext"
        class="nav next"
        color="neutral"
        variant="outline"
        icon="i-lucide-chevron-right"
        aria-label="Successivo"
        @click="mediaSwiper?.slideNext()"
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
import { createMediaSwiper, type MediaSwiper } from '@/utils/mediaSwiper'
import { computed, nextTick, onMounted, onUnmounted, ref, watch } from 'vue'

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
  /** Media prima e dopo quello corrente, null ai bordi della lista */
  prevMedia: MediaSummaryDto | null
  nextMedia: MediaSummaryDto | null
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

const hasPrev = computed(() => props.prevMedia !== null)
const hasNext = computed(() => props.nextMedia !== null)

const slides = computed(() =>
  [props.prevMedia, props.media, props.nextMedia].filter((m): m is MediaSummaryDto => m !== null),
)
const currentSlide = computed(() => (hasPrev.value ? 1 : 0))

function photoUrl(media: MediaSummaryDto): string {
  return pickAsset(media, ['PREVIEW', 'ORIGINAL', 'THUMB_LARGE'])?.url ?? ''
}

function videoUrl(media: MediaSummaryDto): string {
  return pickAsset(media, ['PREVIEW', 'ORIGINAL'])?.url ?? ''
}

function posterUrl(media: MediaSummaryDto): string {
  return pickAsset(media, ['THUMB_LARGE', 'THUMB_SMALL'])?.url ?? ''
}

const swiperEl = ref<HTMLElement | null>(null)
let mediaSwiper: MediaSwiper | null = null

// Fine di uno swipe (o di una freccia): il genitore cambia media, poi il watch qui sotto riallinea Swiper
function onSettled(index: number) {
  if (index > currentSlide.value) emit('next')
  else if (index < currentSlide.value) emit('prev')
}

watch(
  () => slides.value.map((m) => m.mediaId).join(),
  async () => {
    await nextTick()
    mediaSwiper?.show(currentSlide.value)
  },
)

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
  if (swiperEl.value) mediaSwiper = createMediaSwiper(swiperEl.value, currentSlide.value, onSettled)
  void tagsStore.fetchTags()
  window.addEventListener('keydown', onKeydown)
})

onUnmounted(() => {
  mediaSwiper?.destroy()
  mediaSwiper = null
  window.removeEventListener('keydown', onKeydown)
})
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

.swiper {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
}

.swiper-slide {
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
