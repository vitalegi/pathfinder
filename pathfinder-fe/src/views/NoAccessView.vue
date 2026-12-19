<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { useSessionStore } from '@/stores/session'

const auth = useAuthStore()
const session = useSessionStore()
const router = useRouter()
const checking = ref(false)

// I gruppi arrivano nell'access token: dopo che l'amministratore ha assegnato il gruppo serve un token nuovo
async function retry() {
  checking.value = true
  try {
    await auth.refresh().catch(() => false)
    await session.load({ force: true })
    if (session.can('VIEW_MEDIA')) await router.replace({ name: 'home' })
  } finally {
    checking.value = false
  }
}
</script>

<template>
  <main class="no-access">
    <h1 class="title">Non hai accesso</h1>
    <p class="subtitle">
      Il tuo account non è abilitato a vedere i media di Pathfinder. Chiedi a un amministratore di
      darti l'accesso, poi riprova.
    </p>
    <p v-if="auth.user?.email" class="email">{{ auth.user.email }}</p>
    <div class="actions">
      <UButton
        data-test="retry"
        label="Riprova"
        icon="i-lucide-refresh-cw"
        :loading="checking"
        @click="retry"
      />
      <UButton
        data-test="logout"
        label="Esci"
        icon="i-lucide-log-out"
        color="neutral"
        variant="soft"
        @click="auth.logout()"
      />
    </div>
  </main>
</template>

<style scoped>
.no-access {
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
  max-width: 28rem;
  color: var(--ui-text-muted);
}

.email {
  color: var(--ui-text);
}

.actions {
  display: flex;
  gap: 0.5rem;
}
</style>
