<script setup lang="ts">
import type { MediaSummaryDto } from '@/types/media'
import { pickAsset } from '@/types/media'
import { useIsTouchDevice } from '@/composables/useIsTouchDevice'

const props = defineProps<{
  media: MediaSummaryDto
  selected: string[]
  hasPrev: boolean
  hasNext: boolean
}>()

const emit = defineEmits<{
  close: []
  prev: []
  next: []
  toggleSelection: []
}>()

const { isTouch } = useIsTouchDevice()

function selectionIndex(mediaId: string) {
  const index = props.selected.indexOf(mediaId)
  return index >= 0 ? index + 1 : null
}

function assetUrl(kind: 'photo' | 'video'): string {
  return kind === 'photo'
    ? (pickAsset(props.media, ['PREVIEW', 'ORIGINAL', 'THUMB_LARGE'])?.url ?? '')
    : (pickAsset(props.media, ['PREVIEW', 'ORIGINAL'])?.url ?? '')
}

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

<template>
  <div class="viewer" @touchstart="onTouchStart" @touchend="onTouchEnd">
    <div class="check" @click.stop="emit('toggleSelection')">
      {{ selectionIndex(media.mediaId) ?? '○' }}
    </div>

    <button class="close" @click="emit('close')" aria-label="Chiudi">✕</button>

    <button
      v-if="!isTouch && hasPrev"
      class="nav prev"
      @click="emit('prev')"
      aria-label="Precedente"
    >
      ‹
    </button>
    <button
      v-if="!isTouch && hasNext"
      class="nav next"
      @click="emit('next')"
      aria-label="Successivo"
    >
      ›
    </button>

    <video
      v-if="media.kind === 'VIDEO'"
      :src="assetUrl('video')"
      class="media"
      controls
      autoplay
      playsinline
      crossorigin="anonymous"
    ></video>
    <img
      v-else
      :src="assetUrl('photo')"
      class="media"
      :alt="media.filename"
      crossorigin="anonymous"
    />
  </div>
</template>

<style scoped>
.viewer {
  position: fixed;
  inset: 0;
  background: black;
  z-index: 500;
  display: flex;
  align-items: center;
  justify-content: center;
}

.media {
  max-width: 100%;
  max-height: 100%;
  display: block;
}

.check {
  position: fixed;
  top: 20px;
  right: 70px;
  width: 36px;
  height: 36px;
  border-radius: 50%;
  background: white;
  display: flex;
  justify-content: center;
  align-items: center;
  font-size: 20px;
  font-weight: bold;
  z-index: 1000;
  cursor: pointer;
}

.close {
  position: fixed;
  top: 20px;
  right: 20px;
  width: 36px;
  height: 36px;
  border-radius: 50%;
  background: white;
  border: none;
  font-size: 18px;
  z-index: 1000;
  cursor: pointer;
}

.nav {
  position: fixed;
  top: 50%;
  transform: translateY(-50%);
  width: 44px;
  height: 44px;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.85);
  border: none;
  font-size: 24px;
  z-index: 1000;
  cursor: pointer;
}

.prev {
  left: 16px;
}

.next {
  right: 16px;
}
</style>
