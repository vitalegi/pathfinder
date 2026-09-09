<script setup lang="ts">
import { ref } from 'vue'

import PhotoGrid from '@/components/PhotoGrid.vue'
import PhotoViewer from '@/components/PhotoViewer.vue'
import { nextTick } from 'vue'

const photos = [
  'https://picsum.photos/id/1015/1200/800',
  'https://picsum.photos/id/1016/1200/800',
  'https://picsum.photos/id/1018/1200/800',
  'https://picsum.photos/id/1020/1200/800',
  'https://picsum.photos/id/1024/1200/800',
  'https://picsum.photos/id/1025/1200/800',
  'https://picsum.photos/id/1026/1200/800',
  'https://picsum.photos/id/1027/1200/800',
  'https://picsum.photos/id/1028/1200/800',
  'https://picsum.photos/id/1029/1200/800'
]

const selected = ref<string[]>([])

const currentPhoto = ref<string | null>(null)
const lastViewedPhoto = ref<string | null>(null)

function toggleSelection(url: string) {
  const index = selected.value.indexOf(url)

  if (index >= 0) {
    selected.value.splice(index, 1)
  } else {
    selected.value.push(url)
  }
}

function openPhoto(url: string) {
  if (selected.value.length > 0) {
    toggleSelection(url)
    return
  }

  lastViewedPhoto.value = url
  currentPhoto.value = url
}

async function closePhoto() {
  const photo = currentPhoto.value

  currentPhoto.value = null

  await nextTick()

  if (photo) {
    document
      .getElementById(`photo-${encodeURIComponent(photo)}`)
      ?.scrollIntoView({
        block: 'center',
        behavior: 'instant'
      })
  }
}
</script>

<template>
  <div class="selection-counter" v-if="selected.length > 0">
    {{ selected.length }} selezionate
  </div>

  <PhotoGrid v-if="!currentPhoto" :photos="photos" :selected="selected" @open="openPhoto"
    @toggle-selection="toggleSelection" />

  <PhotoViewer v-else :photo="currentPhoto" :selected="selected" @close="closePhoto"
    @toggle-selection="toggleSelection(currentPhoto!)" />
</template>

<style scoped>
.selection-counter {
  position: sticky;
  top: 0;

  text-align: right;
  padding: 1rem;

  background: white;
  z-index: 100;
}
</style>
