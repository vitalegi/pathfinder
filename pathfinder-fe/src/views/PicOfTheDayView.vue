<template>
  <PhotoViewer
    v-if="media"
    :media="media"
    :selected="[]"
    :has-prev="false"
    :has-next="false"
    :selectable="false"
    @close="close"
  />
  <div v-else class="pic-status">
    <p>{{ statusText }}</p>
    <UButton
      v-if="!loading"
      label="Torna alla galleria"
      color="primary"
      variant="ghost"
      @click="close"
    />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import PhotoViewer from '@/components/PhotoViewer.vue'
import { fetchPicOfTheDay } from '@/services/picOfTheDay'
import type { MediaSummaryDto } from '@/types/media'

// "Pic of the day": il media del giorno, scelto dal backend, aperto direttamente nel viewer
const router = useRouter()
const media = ref<MediaSummaryDto | null>(null)
const loading = ref(true)
const failed = ref(false)

const statusText = computed(() => {
  if (loading.value) return 'Caricamento…'
  if (failed.value) return 'Impossibile caricare il media del giorno'
  return 'Non ci sono ancora foto o video'
})

onMounted(async () => {
  try {
    media.value = await fetchPicOfTheDay()
  } catch {
    failed.value = true
  } finally {
    loading.value = false
  }
})

// Aperta dal menu si torna alla pagina di prima; da un link diretto si va alla galleria
function close() {
  if (window.history.state?.back) router.back()
  else router.replace({ name: 'gallery' })
}
</script>

<style scoped>
.pic-status {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 0.75rem;
  padding-top: 30vh;
  color: #6b7280;
}
</style>
