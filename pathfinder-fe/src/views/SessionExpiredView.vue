<template>
  <div class="session-expired">
    <h1>Sessione scaduta</h1>
    <p>La tua sessione non è più valida. Accedi di nuovo per continuare.</p>
    <button class="login-button" @click="handleLogin">Torna al login</button>
  </div>
</template>

<script setup lang="ts">
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()

function handleLogin() {
  void auth.login()
}
</script>

<style scoped>
.session-expired {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  min-height: 100vh;
  gap: 1rem;
  text-align: center;
  padding: 1rem;
}

.login-button {
  padding: 0.75rem 2rem;
  font-size: 1rem;
  border: none;
  border-radius: 6px;
  background: var(--ui-primary);
  color: var(--ui-text-inverted);
  cursor: pointer;
}
</style>
