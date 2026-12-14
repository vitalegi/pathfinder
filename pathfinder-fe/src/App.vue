<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import InstallPrompt from '@/components/InstallPrompt.vue'

const auth = useAuthStore()
const route = useRoute()

// Galleria, Accadde oggi e Pic of the day hanno una toolbar o un viewer propri
// (meta.ownToolbar), quindi qui nascondiamo la barra generica per non duplicarla.
const showGlobalMenubar = computed(() => !route.meta.ownToolbar)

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
      <!-- key sul nome della rotta: galleria e "Accadde oggi" usano lo stesso componente e senza key
           Vue riuserebbe l'istanza (niente onMounted, stato della selezione condiviso) -->
      <RouterView v-slot="{ Component, route: viewRoute }">
        <component :is="Component" :key="String(viewRoute.name)" />
      </RouterView>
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
  background: var(--ui-bg-muted);
  border: 1px solid var(--ui-border);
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
