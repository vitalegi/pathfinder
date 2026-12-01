<template>
  <div class="gallery-toolbar">
    <div class="toolbar-left">
      <UButton
        icon="i-lucide-filter"
        size="xl"
        color="primary"
        variant="ghost"
        aria-label="Filtri"
        @click="emit('openFilters')"
      />
      <UDropdownMenu :items="menuItems" :content="{ align: 'start' }">
        <UButton
          icon="i-lucide-ellipsis-vertical"
          size="xl"
          color="primary"
          variant="ghost"
          aria-label="Altre opzioni"
        />
      </UDropdownMenu>
    </div>
    <div class="toolbar-right">
      <UButton
        :label="selectionMode ? 'Annulla' : 'Seleziona'"
        color="primary"
        variant="ghost"
        @click="emit('toggleSelectionMode')"
      />
    </div>
  </div>
</template>

<script setup lang="ts">
import type { DropdownMenuItem } from '@nuxt/ui'
import { useAuthStore } from '@/stores/auth'

defineProps<{
  selectionMode: boolean
}>()

const emit = defineEmits<{
  openFilters: []
  toggleSelectionMode: []
}>()

const auth = useAuthStore()

const menuItems: DropdownMenuItem[] = [
  {
    label: 'Esci',
    icon: 'i-lucide-log-out',
    onSelect: () => auth.logout(),
  },
]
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
