<template>
  <div class="gallery">
    <div
      v-for="item in items"
      :key="item.mediaId"
      :id="`photo-${item.mediaId}`"
      class="photo-wrapper"
      @click="onClick(item.mediaId)"
      @contextmenu.prevent="emit('toggleSelection', item.mediaId)"
      @touchstart="startLongPress(item.mediaId)"
      @touchend="cancelLongPress"
      @touchmove="cancelLongPress"
    >
      <img
        :src="thumbUrl(item)"
        class="photo"
        :alt="item.filename"
        loading="lazy"
        crossorigin="anonymous"
      />

      <div v-if="item.type === 'VIDEO'" class="play-icon">▶</div>

      <div
        v-if="selected.length > 0"
        class="check"
        @click.stop="emit('toggleSelection', item.mediaId)"
      >
        {{ selectionIndex(item.mediaId) ?? '○' }}
      </div>
    </div>

    <div ref="sentinel" class="sentinel"></div>
    <div v-if="loading" class="loading">Caricamento…</div>
  </div>
</template>

<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import type { MediaSummaryDto } from '@/types/media'
import { pickAsset } from '@/types/media'

const props = defineProps<{
  items: MediaSummaryDto[]
  selected: string[]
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

let timer: number | null = null
let longPressTriggered = false

function startLongPress(mediaId: string) {
  longPressTriggered = false
  timer = window.setTimeout(() => {
    longPressTriggered = true
    emit('toggleSelection', mediaId)
  }, 500)
}

function cancelLongPress() {
  if (timer) {
    clearTimeout(timer)
    timer = null
  }
}

function onClick(mediaId: string) {
  if (longPressTriggered) {
    longPressTriggered = false
    return
  }
  emit('open', mediaId)
}

function selectionIndex(mediaId: string) {
  const index = props.selected.indexOf(mediaId)
  return index >= 0 ? index + 1 : null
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
    { rootMargin: '400px' }, // trigger un po' prima di raggiungere il fondo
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
  height: 1px;
}

.loading {
  grid-column: 1 / -1;
  text-align: center;
  padding: 1rem;
  color: #6b7280;
}
</style>
