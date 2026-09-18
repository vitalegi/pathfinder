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
  'https://picsum.photos/id/1030/1200/800',
  'https://picsum.photos/id/1031/1200/800',
  'https://picsum.photos/id/1032/1200/800',
  'https://picsum.photos/id/1033/1200/800',
  'https://picsum.photos/id/1034/1200/800',
  'https://picsum.photos/id/1035/1200/800',
  'https://picsum.photos/id/1036/1200/800',
  'https://picsum.photos/id/1037/1200/800',
  'https://picsum.photos/id/1038/1200/800',
  'https://picsum.photos/id/1039/1200/800',
  'https://picsum.photos/id/1040/1200/800',
  'https://picsum.photos/id/1041/1200/800',
  'https://picsum.photos/id/1042/1200/800',
  'https://picsum.photos/id/1043/1200/800',
  'https://picsum.photos/id/1044/1200/800',
  'https://picsum.photos/id/1045/1200/800',
  'https://picsum.photos/id/1046/1200/800',
  'https://picsum.photos/id/1047/1200/800',
  'https://picsum.photos/id/1048/1200/800',
  'https://picsum.photos/id/1049/1200/800',
  'https://picsum.photos/id/1050/1200/800'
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
