<script setup lang="ts">
import LockButton from '@/components/LockButton.vue'

const props = defineProps<{
  count: number
  /** Senza il permesso DOWNLOAD_MEDIA il pulsante non compare */
  canDownload: boolean
  /** Con il permesso DELETE_MEDIA compare "Elimina" */
  canDelete: boolean
  /** Nel Cestino: "Ripristina" ed "Elimina definitivamente" al posto di "Scarica" ed "Elimina" */
  trash?: boolean
  /** Con il permesso MANAGE_SOCIAL compare la stella "Interessante" */
  canSocial?: boolean
  /** Tutti i selezionati sono già interessanti: la stella toglie il segno */
  allInteresting?: boolean
}>()

const emit = defineEmits<{
  share: []
  download: []
  delete: []
  restore: []
  purge: []
  interesting: [value: boolean]
  post: []
}>()

function label(): string {
  return `${props.count} selezionat${props.count === 1 ? 'o' : 'i'}`
}
</script>

<template>
  <div class="selection-bar">
    <div class="selection-count">{{ label() }}</div>
    <div class="selection-actions">
      <!--<LockButton
        icon="i-lucide-share-2"
        ariaLabel="Condividi"
        :disabled="count === 0"
        @click="emit('share')"
      />-->
      <template v-if="trash">
        <LockButton
          icon="i-lucide-rotate-ccw"
          ariaLabel="Ripristina"
          :disabled="count === 0"
          @click="emit('restore')"
        />
        <LockButton
          icon="i-lucide-trash-2"
          color="error"
          ariaLabel="Elimina definitivamente"
          :disabled="count === 0"
          @click="emit('purge')"
        />
      </template>
      <template v-else>
        <LockButton
          v-if="canSocial"
          :icon="allInteresting ? 'i-lucide-star-off' : 'i-lucide-star'"
          :ariaLabel="allInteresting ? 'Togli da interessanti' : 'Segna come interessanti'"
          :disabled="count === 0"
          @click="emit('interesting', !allInteresting)"
        />
        <LockButton
          v-if="canSocial"
          icon="i-lucide-gallery-horizontal-end"
          ariaLabel="Aggiungi a un post"
          :disabled="count === 0"
          @click="emit('post')"
        />
        <LockButton
          v-if="canDownload"
          icon="i-lucide-download"
          ariaLabel="Scarica"
          :disabled="count === 0"
          @click="emit('download')"
        />
        <LockButton
          v-if="canDelete"
          icon="i-lucide-trash-2"
          color="error"
          ariaLabel="Elimina"
          :disabled="count === 0"
          @click="emit('delete')"
        />
      </template>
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
  background: var(--ui-bg);
  border-top: 1px solid var(--ui-border);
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
