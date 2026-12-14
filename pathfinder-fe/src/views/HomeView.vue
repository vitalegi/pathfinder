<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import GalleryView from './GalleryView.vue'

defineProps<{ mediaId?: string }>()

const auth = useAuthStore()
const route = useRoute()

// La guard rimanda qui chi apre una pagina protetta senza sessione (?redirect=), e il client API a
// sessione scaduta (?expired=1)
const redirect = computed(() =>
  typeof route.query.redirect === 'string' ? route.query.redirect : undefined,
)
const expired = computed(() => route.query.expired === '1')

function handleLogin() {
  void auth.login(redirect.value ? { redirectTo: redirect.value } : {})
}
</script>

<template>
  <GalleryView v-if="auth.isAuthenticated" :media-id="mediaId" />
  <main v-else class="landing">
    <h1 class="title">Pathfinder</h1>
    <p v-if="expired" class="expired">Sessione scaduta: accedi di nuovo per continuare.</p>
    <p v-else class="subtitle">Accedi per vedere la tua galleria foto e video.</p>
    <UButton
      data-test="login"
      label="Accedi"
      size="xl"
      icon="i-lucide-log-in"
      @click="handleLogin"
    />
  </main>
</template>

<style scoped>
.landing {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  min-height: 100vh;
  min-height: 100dvh;
  gap: 1rem;
  padding: 1rem;
  text-align: center;
}

.title {
  font-size: 2rem;
  font-weight: 600;
  color: var(--ui-text-highlighted);
}

.subtitle {
  color: var(--ui-text-muted);
}

.expired {
  color: var(--ui-text);
}
</style>
