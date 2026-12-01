<template>
  <div class="callback-view">
    <p v-if="error">{{ error }}</p>
    <p v-else>Accesso in corso…</p>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const error = ref<string | null>(null)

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
    await router.replace(redirect ?? { name: 'gallery' })
  } catch {
    error.value = 'Accesso non riuscito, riprova'
  }
})
</script>

<style scoped>
.callback-view {
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 100vh;
}
</style>
