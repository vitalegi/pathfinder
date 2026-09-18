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
  const code = route.query.code as string | undefined

  if (!code) {
    error.value = 'Codice di autorizzazione mancante'
    return
  }

  try {
    await auth.handleCallback(code)
    auth.startProactiveRefresh()
    router.replace({ name: 'gallery' })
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
