<template>
  <div class="gallery-toolbar">
    <div class="toolbar-left">
      <UButton
        v-if="backLabel"
        data-test="back"
        icon="i-lucide-arrow-left"
        :label="backLabel"
        size="xl"
        color="primary"
        variant="ghost"
        @click="emit('back')"
      />
      <UDropdownMenu :items="sectionItems" :content="{ align: 'start' }">
        <UButton
          icon="i-lucide-menu"
          size="xl"
          color="primary"
          variant="ghost"
          aria-label="Sezioni"
        />
      </UDropdownMenu>
      <UButton
        v-if="showFilters"
        icon="i-lucide-filter"
        size="xl"
        color="primary"
        variant="ghost"
        aria-label="Filtri"
        @click="emit('openFilters')"
      />
    </div>
    <p v-if="title" class="toolbar-title">{{ title }}</p>
    <div class="toolbar-right">
      <UButton
        v-if="selectable"
        :label="selectionMode ? 'Annulla' : 'Seleziona'"
        color="primary"
        variant="ghost"
        @click="emit('toggleSelectionMode')"
      />
      <UDropdownMenu :items="accountItems" :content="{ align: 'end' }">
        <UButton
          :avatar="{ alt: auth.user?.email, icon: 'i-lucide-user', size: 'sm' }"
          color="neutral"
          variant="ghost"
          aria-label="Account"
        />
      </UDropdownMenu>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import type { DropdownMenuItem } from '@nuxt/ui'
import { useAuthStore } from '@/stores/auth'
import { useSessionStore } from '@/stores/session'

withDefaults(
  defineProps<{
    selectionMode: boolean
    /** Il filtro c'è solo nella galleria: "Accadde oggi" mostra un giorno fisso. */
    showFilters?: boolean
    title?: string
    /** Senza griglia (elenco e dettaglio dei post) non c'è "Seleziona" */
    selectable?: boolean
    /** Pulsante per tornare alla vista di partenza (es. "Mappa" per la galleria aperta da un gruppo della mappa) */
    backLabel?: string
  }>(),
  { showFilters: true, title: undefined, selectable: true, backLabel: undefined },
)

const emit = defineEmits<{
  openFilters: []
  toggleSelectionMode: []
  back: []
}>()

const auth = useAuthStore()
const session = useSessionStore()
const route = useRoute()

// La voce della sezione corrente è evidenziata
const sectionItems = computed<DropdownMenuItem[]>(() =>
  [
    { label: 'Galleria', icon: 'i-lucide-images', to: { name: 'home' }, routeName: 'home' },
    {
      label: 'Pic of the day',
      icon: 'i-lucide-sparkles',
      to: { name: 'pic-of-the-day' },
      routeName: 'pic-of-the-day',
    },
    {
      label: 'Accadde oggi',
      icon: 'i-lucide-calendar-heart',
      to: { name: 'on-this-day' },
      routeName: 'on-this-day',
    },
    {
      label: 'Mi sento fortunato',
      icon: 'i-lucide-dices',
      to: { name: 'lucky' },
      routeName: 'lucky',
    },
    { label: 'Mappa', icon: 'i-lucide-map', to: { name: 'map' }, routeName: 'map' },
    ...(session.can('MANAGE_SOCIAL')
      ? [{ label: 'Social', icon: 'i-lucide-star', to: { name: 'social' }, routeName: 'social' }]
      : []),
    ...(session.can('DELETE_MEDIA')
      ? [{ label: 'Cestino', icon: 'i-lucide-trash-2', to: { name: 'trash' }, routeName: 'trash' }]
      : []),
  ].map(({ routeName, ...item }) => ({
    ...item,
    // "Social" resta evidenziato anche nell'elenco e nel dettaglio dei post (social-posts, social-post)
    color: String(route.name ?? '').startsWith(routeName) ? 'primary' : undefined,
  })),
)

const accountItems = computed<DropdownMenuItem[][]>(() => [
  ...(auth.user?.email ? [[{ label: auth.user.email, type: 'label' as const }]] : []),
  [{ label: 'Esci', icon: 'i-lucide-log-out', onSelect: () => auth.logout() }],
])
</script>

<style scoped>
.gallery-toolbar {
  position: sticky;
  top: 0;
  z-index: 50;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.5rem;
  padding: 0.375rem 0.5rem;
  background: var(--ui-bg);
  border-bottom: 1px solid var(--ui-border);
}

.toolbar-left,
.toolbar-right {
  display: flex;
  align-items: center;
  gap: 0.125rem;
}

.toolbar-title {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-weight: 600;
  color: var(--ui-text-highlighted);
}
</style>
