<template>
  <div class="viewer" @touchstart="onTouchStart" @touchend="onTouchEnd">
    <Button outlined class="check" severity="secondary" @click="emit('toggleSelection')">
      {{ selectionIndex ?? '' }}
    </Button>
    <Button class="close" severity="secondary" @click="emit('close')" aria-label="Chiudi">✕</Button>

    <Button
      v-if="!isTouch && hasPrev"
      class="nav prev"
      outlined
      severity="secondary"
      @click="emit('prev')"
      aria-label="Precedente"
    >
      <span class="pi pi-angle-left" style="font-size: 40px"></span>
    </Button>
    <Button
      v-if="!isTouch && hasNext"
      class="nav next"
      outlined
      severity="secondary"
      @click="emit('next')"
      aria-label="Successivo"
    >
      <span class="pi pi-angle-right" style="font-size: 40px"></span>
    </Button>

    <video
      v-if="media.kind === 'VIDEO'"
      :src="assetUrl('video')"
      class="media"
      controls
      autoplay
      playsinline
    ></video>
    <img v-else :src="assetUrl('photo')" class="media" :alt="media.filename" />
  </div>
</template>

<script setup lang="ts">
import type { MediaSummaryDto } from '@/types/media'
import { pickAsset } from '@/types/media'
import { useIsTouchDevice } from '@/composables/useIsTouchDevice'
import { computed } from 'vue'
import { Button } from 'primevue'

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

const selectionIndex = computed(() => {
  const index = props.selected.indexOf(props.media.mediaId)
  return index >= 0 ? index + 1 : null
})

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

.p-button {
  width: 36px;
  height: 36px;
}

.check {
  position: fixed;
  top: 20px;
  right: 70px;
  font-size: 16px;
  border-radius: 50%;
}

.close {
  position: fixed;
  top: 20px;
  right: 20px;
  border-radius: 50%;
  border: none;
  font-size: 20px;
  z-index: 1000;
}

.nav {
  position: fixed;
  top: 50%;
  transform: translateY(-50%);
  width: 44px;
  height: 44px;
  border-radius: 50%;
  font-size: 40px;
}

.prev {
  left: 16px;
}

.next {
  right: 16px;
}
</style>
