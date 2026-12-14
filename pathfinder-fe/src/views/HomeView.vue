<script setup lang="ts">
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()

function handleLogin() {
  void auth.login()
}
</script>

<template>
  <main class="landing">
    <h1>Pathfinder</h1>
    <p>Accedi per vedere la tua galleria foto e video.</p>
    <button class="login-button" @click="handleLogin">Accedi</button>
  </main>
</template>

<style scoped>
.landing {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  min-height: 100vh;
  gap: 1rem;
  text-align: center;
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
