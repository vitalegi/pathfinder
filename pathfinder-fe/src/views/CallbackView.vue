<template>
  <main class="callback-view">
    <template v-if="error">
      <p class="error">{{ error }}</p>
      <UButton data-test="retry" label="Riprova" icon="i-lucide-rotate-cw" @click="retry" />
    </template>
    <p v-else class="progress">Accesso in corso…</p>
  </main>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

/** Pagina d'appoggio al ritorno dalla Hosted UI: completa il login o permette di riprovarlo. */
const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const error = ref<string | null>(null)

function retry() {
  void auth.login()
}

onMounted(async () => {
  const code = typeof route.query.code === 'string' ? route.query.code : undefined
  const state = typeof route.query.state === 'string' ? route.query.state : null

  if (!code) {
    error.value = 'Codice di autorizzazione mancante'
    return
  }

  try {
    // lo state viene confrontato con quello inviato alla Hosted UI; la risposta è la pagina
    // da riaprire, se il login era partito da un link interno
    const redirect = await auth.handleCallback(code, state)
    auth.startProactiveRefresh()
    await router.replace(redirect ?? { name: 'home' })
  } catch {
    error.value = 'Accesso non riuscito, riprova'
  }
})
</script>

<style scoped>
.callback-view {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 1rem;
  min-height: 100vh;
  min-height: 100dvh;
  padding: 1rem;
  text-align: center;
}

.progress {
  color: var(--ui-text-muted);
}

.error {
  color: var(--ui-text);
}
</style>
