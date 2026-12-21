<script setup lang="ts">
defineProps<{
  open: boolean
  title: string
  description: string
  confirmLabel: string
  /** Operazione in corso: il pulsante di conferma mostra il caricamento */
  loading?: boolean
}>()

const emit = defineEmits<{
  'update:open': [value: boolean]
  confirm: []
}>()
</script>

<template>
  <UModal
    :open="open"
    :title="title"
    :description="description"
    @update:open="(value: boolean) => emit('update:open', value)"
  >
    <template #footer>
      <div class="confirm-actions">
        <UButton
          data-test="cancel"
          label="Annulla"
          color="neutral"
          variant="ghost"
          @click="emit('update:open', false)"
        />
        <UButton
          data-test="confirm"
          :label="confirmLabel"
          color="error"
          :loading="loading"
          @click="emit('confirm')"
        />
      </div>
    </template>
  </UModal>
</template>

<style scoped>
.confirm-actions {
  display: flex;
  justify-content: flex-end;
  gap: 0.5rem;
  width: 100%;
}
</style>
