<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import type { MediaSummaryDto } from '@/types/media'
import { prepareShareFiles, shareFiles } from '@/services/mediaShare'

const props = defineProps<{
  open: boolean
  /** Media da condividere, nell'ordine in cui vanno pubblicati */
  media: MediaSummaryDto[]
  /** Didascalia del post: "Copia didascalia" la mette negli appunti */
  caption?: string
}>()

const emit = defineEmits<{
  'update:open': [value: boolean]
}>()

const files = ref<File[] | null>(null)
const done = ref(0)
const error = ref<string | null>(null)
const sharing = ref(false)
const copied = ref(false)
// Ogni apertura scarica di nuovo: una preparazione superata (finestra chiusa e riaperta) si ignora
let run = 0

async function prepare() {
  const current = ++run
  files.value = null
  done.value = 0
  error.value = null
  try {
    const prepared = await prepareShareFiles(props.media, (n) => {
      if (current === run) done.value = n
    })
    if (current === run) files.value = prepared
  } catch (e) {
    if (current === run) error.value = e instanceof Error ? e.message : 'Download non riuscito'
  }
}

watch(
  () => props.open,
  (open) => {
    copied.value = false
    if (open) void prepare()
    else {
      run++
      files.value = null
    }
  },
  { immediate: true },
)

// Su iPhone il pannello di sistema offre "Salva immagini" e Instagram; su desktop i file si scaricano
const canShareFiles = computed(
  () =>
    files.value !== null &&
    typeof navigator.share === 'function' &&
    navigator.canShare?.({ files: files.value }) === true,
)

const status = computed(() => {
  if (error.value) return error.value
  if (files.value)
    return files.value.length === 1 ? 'File pronto' : `${files.value.length} file pronti`
  return `Preparazione dei file… ${done.value}/${props.media.length}`
})

async function share() {
  if (!files.value) return
  sharing.value = true
  try {
    await shareFiles(files.value)
  } catch (e) {
    error.value = e instanceof Error ? e.message : 'Condivisione non riuscita'
  } finally {
    sharing.value = false
  }
}

async function copyCaption() {
  if (!props.caption) return
  await navigator.clipboard.writeText(props.caption)
  copied.value = true
}
</script>

<template>
  <UModal
    :open="open"
    title="Condividi"
    :description="
      media.length === 1
        ? '1 media, a piena qualità'
        : `${media.length} media, a piena qualità, in ordine`
    "
    @update:open="(value: boolean) => emit('update:open', value)"
  >
    <template #body>
      <p data-test="status" :class="{ 'share-error': error }">{{ status }}</p>
      <UProgress
        v-if="!files && !error"
        :model-value="done"
        :max="media.length"
        size="sm"
        class="mt-3"
      />
      <p v-if="files && canShareFiles" class="share-hint">
        Nel pannello scegli "Salva immagini" per averle nel Rullino, oppure direttamente l'app.
      </p>
    </template>
    <template #footer>
      <div class="share-actions">
        <UButton
          v-if="caption"
          data-test="copy-caption"
          :icon="copied ? 'i-lucide-check' : 'i-lucide-copy'"
          :label="copied ? 'Copiata' : 'Copia didascalia'"
          color="neutral"
          variant="outline"
          @click="copyCaption"
        />
        <UButton
          v-if="error && !files"
          data-test="retry"
          label="Riprova"
          color="neutral"
          variant="ghost"
          @click="prepare"
        />
        <UButton
          data-test="share"
          :icon="canShareFiles || !files ? 'i-lucide-share' : 'i-lucide-download'"
          :label="canShareFiles || !files ? 'Condividi' : 'Scarica'"
          :disabled="!files"
          :loading="(!files && !error) || sharing"
          @click="share"
        />
      </div>
    </template>
  </UModal>
</template>

<style scoped>
.share-error {
  color: var(--ui-error);
}

.share-hint {
  margin-top: 0.75rem;
  font-size: 0.875rem;
  color: var(--ui-text-muted);
}

.share-actions {
  display: flex;
  flex-wrap: wrap;
  justify-content: flex-end;
  gap: 0.5rem;
  width: 100%;
}
</style>
