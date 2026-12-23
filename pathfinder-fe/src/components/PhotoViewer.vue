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
            <!--
              Video: un <video> per slide, già a tutto schermo anche accanto al media corrente. Quando lo diventa
              riparte lo stesso elemento: nessun cambio di elemento, niente sfarfallio. Controlli di Media Chrome
              al posto di quelli nativi (che su iOS prendono gli swipe).
              L'anteprima è il poster di Media Chrome, che resta sopra il video finché non arriva l'evento
              playing (primo fotogramma pronto). Il poster del <video> no: iOS lo toglie appena il video inizia
              a caricare e lascia un fotogramma vuoto.
            -->
            <media-controller v-if="slide.kind === 'VIDEO'" class="player">
              <video
                slot="media"
                :src="videoUrl(slide)"
                preload="none"
                playsinline
                @play="onVideoEvent(slide, true)"
                @pause="onVideoEvent(slide, false)"
                @ended="onVideoEvent(slide, false)"
              ></video>
              <media-poster-image slot="poster" :src="posterUrl(slide)"></media-poster-image>
              <!-- Mentre il dito è sulla barra (es. trascinando l'avanzamento) lo swipe è bloccato -->
              <media-control-bar @pointerdown="lockSwipe">
                <media-play-button></media-play-button>
                <media-time-range></media-time-range>
                <media-time-display showduration></media-time-display>
              </media-control-bar>
            </media-controller>
            <div v-else class="swiper-zoom-container">
              <img :src="photoUrl(slide)" class="media" :alt="slide.filename" />
            </div>
          </div>
        </div>
      </div>

      <div class="actions">
        <UButton
          v-if="lucky"
          class="lucky rounded-full"
          color="primary"
          variant="soft"
          icon="i-lucide-dices"
          label="Più fortunato"
          :disabled="!hasNext"
          @click="emit('next')"
        />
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
          v-if="canSocial && !trash"
          class="round interesting"
          :class="{ marked: media.interesting }"
          color="neutral"
          variant="soft"
          icon="i-lucide-star"
          :aria-label="media.interesting ? 'Togli da interessanti' : 'Segna come interessante'"
          :aria-pressed="media.interesting"
          @click="emit('interesting', !media.interesting)"
        />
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
        <template v-else-if="trash">
          <UButton
            class="round restore"
            color="neutral"
            variant="soft"
            icon="i-lucide-rotate-ccw"
            aria-label="Ripristina"
            @click="emit('restore')"
          />
          <UButton
            class="round purge"
            color="error"
            variant="soft"
            icon="i-lucide-trash-2"
            aria-label="Elimina definitivamente"
            @click="emit('purge')"
          />
        </template>
        <template v-else>
          <UButton
            v-if="canDownload"
            class="round download"
            color="neutral"
            variant="soft"
            icon="i-lucide-download"
            aria-label="Scarica"
            @click="emit('download')"
          />
          <UButton
            v-if="canDelete"
            class="round delete"
            color="neutral"
            variant="soft"
            icon="i-lucide-trash-2"
            aria-label="Elimina"
            @click="emit('delete')"
          />
        </template>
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
        :editable="editable"
        @show-all="infoMode = 'all'"
        @edit="emit('edit')"
      />

      <div
        v-if="!isWide && infoMode === 'all'"
        class="overlay-all"
        aria-label="Tutte le informazioni"
      >
        <div class="overlay-scroll">
          <MediaInfoDetails
            :media="media"
            :tags="resolvedTags"
            :editable="editable"
            @edit="emit('edit')"
          />
        </div>
      </div>
    </div>

    <aside
      v-if="isWide && infoMode !== 'none'"
      class="side-panel"
      aria-label="Informazioni sul media"
    >
      <MediaInfoDetails
        :media="media"
        :tags="resolvedTags"
        :editable="editable"
        @edit="emit('edit')"
      />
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
  /** Senza il permesso DOWNLOAD_MEDIA il pulsante "Scarica" non compare */
  canDownload: boolean
  /** Con il permesso DELETE_MEDIA compare "Elimina" */
  canDelete: boolean
  /** Con il permesso EDIT_MEDIA compare la matita per modificare data, posizione e tag */
  canEdit?: boolean
  /** Con il permesso MANAGE_SOCIAL compare la stella per segnare il media come "interessante" */
  canSocial?: boolean
  /** Media nel Cestino: "Ripristina" ed "Elimina definitivamente" al posto di "Scarica" ed "Elimina" */
  trash?: boolean
  /** "Mi sento fortunato": il pulsante "Più fortunato" passa al media successivo, un altro a caso */
  lucky?: boolean
}>()

const emit = defineEmits<{
  close: []
  prev: []
  next: []
  toggleSelection: []
  download: []
  delete: []
  restore: []
  purge: []
  edit: []
  interesting: [value: boolean]
}>()

const { isTouch } = useIsTouchDevice()
const isWide = useMediaQuery('(min-width: 900px)')
const tagsStore = useTagsStore()

const infoMode = ref<InfoMode>('none')
// La matita sta nel pannello "i" (meno pulsanti in alto); nel Cestino non si modifica
const editable = computed(() => Boolean(props.canEdit) && !props.trash)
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

// La classe swiper-no-swiping non basta: Swiper non la trova attraverso gli shadow DOM annidati di Media
// Chrome. Si blocca lo swipe al tocco sulla barra e lo si sblocca al rilascio, ovunque avvenga.
// Non su pointercancel: su touch il browser lo manda appena il dito si muove, ma il tocco continua
// (e Swiper lo segue con gli eventi touch) fino a touchend.
const RELEASE_EVENTS = ['pointerup', 'touchend', 'touchcancel'] as const

function lockSwipe() {
  mediaSwiper?.lockSwipe(true)
  RELEASE_EVENTS.forEach((type) => window.addEventListener(type, unlockSwipe))
}

function unlockSwipe() {
  mediaSwiper?.lockSwipe(false)
  RELEASE_EVENTS.forEach((type) => window.removeEventListener(type, unlockSwipe))
}

function onVideoEvent(slide: MediaSummaryDto, playing: boolean) {
  if (slide.mediaId === props.media.mediaId) videoPlaying.value = playing
}

// Parte solo il video del media corrente; quelli accanto restano fermi sul poster
function syncVideos() {
  swiperEl.value?.querySelectorAll<HTMLElement>('[data-media-id]').forEach((slide) => {
    const video = slide.querySelector('video')
    if (!video) return
    if (slide.dataset.mediaId === props.media.mediaId) video.play()?.catch(() => {})
    else video.pause()
  })
}

watch(
  () => props.media.mediaId,
  async () => {
    await nextTick()
    syncVideos()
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
  // web component dei controlli video, caricati solo quando serve il viewer
  void import('media-chrome')
  syncVideos()
  void tagsStore.fetchTags()
  window.addEventListener('keydown', onKeydown)
})

onUnmounted(() => {
  unlockSwipe()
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

/* Player a tutto schermo fin dall'inizio: poster e video occupano lo stesso spazio (niente salto di misura) */
.player {
  display: block;
  width: 100%;
  height: 100%;
  --media-background-color: transparent;
  --media-primary-color: var(--ui-text-highlighted);
  --media-secondary-color: transparent;
  --media-control-background: transparent;
  --media-control-hover-background: color-mix(in oklab, var(--ui-bg) 40%, transparent);
  --media-range-track-background: color-mix(in oklab, var(--ui-text-highlighted) 30%, transparent);
  --media-range-bar-color: var(--ui-primary);
  --media-text-color: var(--ui-text-highlighted);
  --media-font-family: inherit;
}

.player video {
  width: 100%;
  height: 100%;
  object-fit: contain;
}

.player media-control-bar {
  width: 100%;
  box-sizing: border-box;
  /* margine dai bordi per play e minutaggio (anche con il telefono in orizzontale) */
  padding: 0 max(12px, env(safe-area-inset-right)) env(safe-area-inset-bottom)
    max(12px, env(safe-area-inset-left));
  background: color-mix(in oklab, var(--ui-bg) 60%, transparent);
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
.delete,
.restore,
.purge,
.interesting,
.check {
  border: none;
}

/* Stella piena e nel colore del tema per un media già "interessante" */
.interesting.marked {
  color: var(--ui-primary);
}

.interesting.marked :deep(svg path) {
  fill: currentColor;
}

.close :deep(svg),
.download :deep(svg),
.delete :deep(svg),
.restore :deep(svg),
.purge :deep(svg) {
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

/* La barra dei controlli del video occupa il fondo: la riga sale sopra di lei. */
.summary-line.video {
  bottom: calc(env(safe-area-inset-bottom) + 60px);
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
