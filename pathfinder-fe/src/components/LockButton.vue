<template>
  <Button
    :icon="icon"
    text
    size="large"
    rounded
    :severity="severity"
    :disabled="disabled || locked"
    :aria-label="ariaLabel"
    @click="onClick"
  />
</template>

<script setup lang="ts">
import { ref } from 'vue'
import Button from 'primevue/button'

const props = withDefaults(
  defineProps<{
    icon: string
    ariaLabel: string
    disabled?: boolean
    severity?: string
    lockMs?: number
  }>(),
  {
    disabled: false,
    severity: undefined,
    lockMs: 1000,
  },
)

const emit = defineEmits<{
  click: []
}>()

// Il lock è interno al componente: chi lo usa emette solo 'click' quando
// l'azione è effettivamente permessa, senza doversi preoccupare di gestire
// stato/timer per evitare doppi click.
const locked = ref(false)

function onClick(): void {
  if (locked.value) return
  locked.value = true
  emit('click')
  setTimeout(() => {
    locked.value = false
  }, props.lockMs)
}
</script>
