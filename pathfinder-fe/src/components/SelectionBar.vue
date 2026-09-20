<script setup lang="ts">
import Button from 'primevue/button'

const props = defineProps<{
  count: number
}>()

const emit = defineEmits<{
  share: []
  download: []
  delete: []
}>()

function label(): string {
  return `${props.count} selezionat${props.count === 1 ? 'o' : 'i'}`
}
</script>

<template>
  <div class="selection-bar">
    <div class="selection-count">{{ label() }}</div>
    <div class="selection-actions">
      <Button
        icon="pi pi-share-alt"
        text
        rounded
        :disabled="count === 0"
        aria-label="Condividi"
        @click="emit('share')"
      />
      <Button
        icon="pi pi-download"
        text
        rounded
        :disabled="count === 0"
        aria-label="Scarica"
        @click="emit('download')"
      />
      <Button
        icon="pi pi-trash"
        text
        rounded
        severity="danger"
        :disabled="count === 0"
        aria-label="Elimina"
        @click="emit('delete')"
      />
    </div>
  </div>
</template>

<style scoped>
.selection-bar {
  position: fixed;
  left: 0;
  right: 0;
  bottom: 0;
  z-index: 200;
  display: flex;
  align-items: center;
  justify-content: flex-end;
  padding: 0.625rem 0.75rem;
  background: white;
  border-top: 1px solid #e5e7eb;
}

.selection-count {
  position: absolute;
  left: 50%;
  transform: translateX(-50%);
  font-weight: 600;
}

.selection-actions {
  display: flex;
  gap: 0.5rem;
}
</style>
