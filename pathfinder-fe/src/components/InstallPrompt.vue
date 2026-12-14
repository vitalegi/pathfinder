<template>
  <div v-if="pwa.canInstall" class="install-banner">
    <span>Aggiungi Pathfinder alla schermata Home per un accesso più rapido</span>
    <div class="actions">
      <button class="install" @click="install">Aggiungi</button>
      <button class="dismiss" @click="pwa.dismiss()">Non ora</button>
    </div>
  </div>
</template>

<script setup lang="ts">
import { usePwaStore } from '@/stores/pwa'

const pwa = usePwaStore()

async function install() {
  await pwa.promptInstall()
}
</script>

<style scoped>
.install-banner {
  position: fixed;
  left: 1rem;
  right: 1rem;
  bottom: 1rem;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 1rem;
  padding: 0.75rem 1rem;
  background: var(--ui-bg-elevated);
  color: var(--ui-text-highlighted);
  border: 1px solid var(--ui-border);
  border-radius: 8px;
  z-index: 1000;
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.3);
}

.actions {
  display: flex;
  gap: 0.5rem;
  flex-shrink: 0;
}

button {
  border: none;
  border-radius: 6px;
  padding: 0.4rem 0.8rem;
  cursor: pointer;
  font-size: 0.9rem;
}

.install {
  background: var(--ui-primary);
  color: var(--ui-text-inverted);
}

.dismiss {
  background: transparent;
  color: var(--ui-text-muted);
}
</style>
