<template>
  <div ref="scrollEl" class="gallery-scroll">
    <div class="gallery-spacer" :style="{ height: `${rowVirtualizer.getTotalSize()}px` }">
      <div
        v-for="virtualRow in rowVirtualizer.getVirtualItems()"
        :key="elementKey(virtualRow.key)"
        class="gallery-row"
        :style="{
          transform: `translateY(${virtualRow.start}px)`,
          gridTemplateColumns: `repeat(${columns}, ${cellSize}px)`,
          gap: `${GAP}px`,
        }"
      >
        <PhotoCell
          v-for="item in rows[virtualRow.index]"
          :key="item.mediaId"
          :item="item"
          :selection-mode="selectionMode"
          :is-selected="selected.includes(item.mediaId)"
          :selection-index="selectionIndexOf(item.mediaId)"
          :style="{ width: `${cellSize}px`, height: `${cellSize}px` }"
          @open="emit('open', $event)"
          @toggle-selection="emit('toggleSelection', $event)"
        />
      </div>
    </div>

    <div v-if="loading" class="status-row">Caricamento…</div>
    <div v-else-if="hasMore" class="status-row">
      <Button label="Carica di più" text @click="emit('loadMore')" />
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useVirtualizer } from '@tanstack/vue-virtual'
import type { MediaSummaryDto } from '@/types/media'
import PhotoCell from '@/components/PhotoCell.vue'
import Button from 'primevue/button'
import { useElementWidth } from '@/composables/useElementWidth'

const props = defineProps<{
  items: MediaSummaryDto[]
  selected: string[]
  selectionMode: boolean
  loading: boolean
  hasMore: boolean
}>()

const emit = defineEmits<{
  open: [mediaId: string]
  toggleSelection: [mediaId: string]
  loadMore: []
}>()

// --- Layout: colonne fisse su mobile, variabili (300px per cella) su desktop ---
// Stesse regole già in uso prima della virtualizzazione, solo spostate qui
// perché ora servono anche per calcolare l'altezza stimata di ogni riga.
const GAP = 6
const MOBILE_BREAKPOINT = 640
const DESKTOP_CELL_TARGET = 300

const scrollEl = ref<HTMLElement | null>(null)
const containerWidth = useElementWidth(scrollEl)

const columns = computed(() => {
  const width = containerWidth.value
  if (width <= 0) return 3
  if (width < MOBILE_BREAKPOINT) return 3
  return Math.max(3, Math.floor((width + GAP) / (DESKTOP_CELL_TARGET + GAP)))
})

const cellSize = computed(() => {
  const width = containerWidth.value
  if (width <= 0 || columns.value <= 0) return 0
  return Math.floor((width - GAP * (columns.value - 1)) / columns.value)
})

const rowHeight = computed(() => cellSize.value + GAP)

// --- Righe: ogni riga virtuale contiene `columns` foto ---
function chunk<T>(arr: T[], size: number): T[][] {
  if (size <= 0) return []
  const result: T[][] = []
  for (let i = 0; i < arr.length; i += size) {
    result.push(arr.slice(i, i + size))
  }
  return result
}

const rows = computed(() => chunk(props.items, columns.value))

function selectionIndexOf(mediaId: string): number | null {
  const index = props.selected.indexOf(mediaId)
  return index >= 0 ? index + 1 : null
}

function elementKey(key: number | string | bigint): number | string {
  if (typeof key === 'bigint') {
    return key.toString()
  }
  return key
}

// --- Virtualizzatore verticale: una riga = un item virtuale ---
// Righe di altezza nota e fissa (celle sempre quadrate), quindi niente
// misurazione dinamica: estimateSize basta ed è sempre esatto.
const rowVirtualizer = useVirtualizer(
  computed(() => ({
    count: rows.value.length,
    getScrollElement: () => scrollEl.value,
    estimateSize: () => rowHeight.value,
    overscan: 6,
  })),
)

// estimateSize cambia quando cambia rowHeight (resize finestra), ma il
// virtualizzatore mette in cache l'altezza già calcolata per le righe già
// viste: senza questo watcher, ridimensionando la finestra le celle si
// adattano in larghezza (legata direttamente a cellSize via style) ma lo
// spazio verticale tra le righe resta quello vecchio. measure() forza lo
// scarto della cache e il ricalcolo con il nuovo estimateSize.
watch(rowHeight, () => rowVirtualizer.value.measure())

// --- Trigger caricamento pagina successiva ---
// Sostituisce il vecchio IntersectionObserver su un sentinel: qui il
// sentinel non è garantito essere renderizzato, quindi controlliamo
// direttamente l'ultimo indice visibile rispetto al totale righe caricate.
watch(
  () => rowVirtualizer.value.getVirtualItems(),
  (virtualItems) => {
    const last = virtualItems[virtualItems.length - 1]
    if (!last) return
    if (last.index >= rows.value.length - 1 && props.hasMore && !props.loading) {
      emit('loadMore')
    }
  },
)
</script>

<style scoped>
.gallery-scroll {
  height: 100%;
  overflow-y: auto;
  overflow-x: hidden;

  /* Firefox */
  scrollbar-width: none;
}

.gallery-scroll::-webkit-scrollbar {
  /* Chrome, Safari, Edge */
  display: none;
}

.gallery-spacer {
  position: relative;
  width: 100%;
}

.gallery-row {
  position: absolute;
  top: 0;
  left: 0;
  display: grid;
  justify-content: center;
}

.status-row {
  text-align: center;
  padding: 1rem;
  color: #6b7280;
}
</style>
