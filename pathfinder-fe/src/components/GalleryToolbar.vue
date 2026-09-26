<template>
  <div class="gallery-toolbar">
    <div class="toolbar-left">
      <Button
        icon="pi pi-filter"
        size="large"
        text
        rounded
        aria-label="Filtri"
        @click="emit('openFilters')"
      />
      <Button
        icon="pi pi-ellipsis-v"
        size="large"
        text
        rounded
        aria-label="Altre opzioni"
        @click="toggleMenu"
      />
      <Menu ref="menu" :model="menuItems" popup />
    </div>
    <div class="toolbar-right">
      <Button
        :label="selectionMode ? 'Annulla' : 'Seleziona'"
        text
        @click="emit('toggleSelectionMode')"
      />
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import Button from 'primevue/button'
import Menu from 'primevue/menu'
import { useAuthStore } from '@/stores/auth'

defineProps<{
  selectionMode: boolean
}>()

const emit = defineEmits<{
  openFilters: []
  toggleSelectionMode: []
}>()

const auth = useAuthStore()
const menu = ref()

const menuItems = [
  {
    label: 'Esci',
    icon: 'pi pi-sign-out',
    command: () => auth.logout(),
  },
]

function toggleMenu(event: Event) {
  menu.value?.toggle(event)
}
</script>

<style scoped>
.gallery-toolbar {
  position: sticky;
  top: 0;
  z-index: 50;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0.375rem 0.5rem;
  background: white;
  border-bottom: 1px solid #e5e7eb;
}

.toolbar-left {
  display: flex;
  align-items: center;
  gap: 0.125rem;
}
</style>
