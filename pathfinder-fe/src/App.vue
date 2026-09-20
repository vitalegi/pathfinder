<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import Menubar from 'primevue/menubar'
import Button from 'primevue/button'
import { useAuthStore } from '@/stores/auth'
import InstallPrompt from '@/components/InstallPrompt.vue'

const auth = useAuthStore()
const router = useRouter()
const route = useRoute()

// La galleria ha una toolbar dedicata (filtro, menu con logout, Seleziona),
// quindi qui nascondiamo la Menubar generica per non duplicarla.
const showGlobalMenubar = computed(() => route.name !== 'gallery')

// command invece di url: url renderizza un vero <a href>, che scatena una
// navigazione browser nativa (reload completo) invece che client-side
const items = computed(() => [
  { label: 'Home', command: () => router.push('/') },
  ...(auth.isAuthenticated ? [{ label: 'Gallery', command: () => router.push('/gallery') }] : []),
])

function handleLogout() {
  auth.logout()
}
</script>

<template>
  <Menubar v-if="showGlobalMenubar" :model="items">
    <template #end>
      <Button
        v-if="auth.isAuthenticated"
        label="Esci"
        severity="secondary"
        text
        @click="handleLogout"
      />
    </template>
  </Menubar>

  <main class="container">
    <RouterView />
  </main>

  <InstallPrompt />
</template>

<style scoped>
.container {
  max-width: 1200px;
  margin: 0 auto;
  padding-top: 2rem;
  text-align: center;
}
</style>
