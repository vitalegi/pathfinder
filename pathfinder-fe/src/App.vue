<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import InstallPrompt from '@/components/InstallPrompt.vue'

const auth = useAuthStore()
const route = useRoute()

// La galleria ha una toolbar dedicata (filtro, menu con logout, Seleziona),
// quindi qui nascondiamo la barra generica per non duplicarla.
const showGlobalMenubar = computed(() => route.name !== 'gallery')

function handleLogout() {
  auth.logout()
}
</script>

<template>
  <UApp>
    <nav v-if="showGlobalMenubar" class="menubar" aria-label="Navigazione principale">
      <div class="menubar-links">
        <UButton label="Home" to="/" color="neutral" variant="ghost" />
        <UButton
          v-if="auth.isAuthenticated"
          label="Gallery"
          to="/gallery"
          color="neutral"
          variant="ghost"
        />
      </div>
      <UButton
        v-if="auth.isAuthenticated"
        label="Esci"
        color="neutral"
        variant="ghost"
        @click="handleLogout"
      />
    </nav>

    <main class="container">
      <RouterView />
    </main>

    <InstallPrompt />
  </UApp>
</template>

<style scoped>
.menubar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.5rem;
  padding: 0.5rem;
  background: #f8fafc;
  border: 1px solid #e2e8f0;
  border-radius: 6px;
}

.menubar-links {
  display: flex;
  gap: 0.25rem;
}

.container {
  max-width: 1200px;
  margin: 0 auto;
  padding-top: 1rem;
  text-align: center;
}
</style>
