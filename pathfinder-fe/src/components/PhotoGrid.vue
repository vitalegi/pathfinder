<template>
  <div ref="scrollEl" class="gallery-scroll">
    <div class="gallery-spacer" :style="{ height: `${rowVirtualizer.getTotalSize()}px` }">
      <template
        v-for="virtualRow in rowVirtualizer.getVirtualItems()"
        :key="elementKey(virtualRow.key)"
      >
        <h2
          v-if="rows[virtualRow.index]?.kind === 'header'"
          class="gallery-section"
          :style="{
            transform: `translateY(${virtualRow.start}px)`,
            height: `${SECTION_HEIGHT}px`,
            ...columnBox,
          }"
        >
          {{ (rows[virtualRow.index] as HeaderRow).label }}
        </h2>
        <div
          v-else
          class="gallery-row"
          :style="{
            transform: `translateY(${virtualRow.start}px)`,
            gridTemplateColumns: `repeat(${columns}, ${cellSize}px)`,
            gap: `${GAP}px`,
            ...columnBox,
          }"
        >
          <PhotoCell
            v-for="item in (rows[virtualRow.index] as ItemsRow | undefined)?.items ?? []"
            :key="item.mediaId"
            :item="item"
            :selection-mode="selectionMode"
            :is-selected="selected.includes(item.mediaId)"
            :selection-index="selectionIndexOf(item.mediaId)"
            :dim-used="dimUsed"
            :style="{ width: `${cellSize}px`, height: `${cellHeight(item)}px` }"
            @open="emit('open', $event)"
            @toggle-selection="emit('toggleSelection', $event)"
          />
        </div>
      </template>
    </div>

    <div v-if="loading" class="status-row">Caricamento…</div>
    <div v-else-if="hasMore" class="status-row">
      <UButton label="Carica di più" color="primary" variant="ghost" @click="emit('loadMore')" />
    </div>
    <div v-else-if="items.length === 0 && emptyText" class="status-row">{{ emptyText }}</div>
  </div>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useVirtualizer } from '@tanstack/vue-virtual'
import type { MediaSummaryDto } from '@/types/media'
import PhotoCell from '@/components/PhotoCell.vue'
import { useElementWidth } from '@/composables/useElementWidth'
import { buildRows, type GridRow, type HeaderRow, type ItemsRow } from '@/utils/galleryRows'
import { photoHeight } from '@/utils/picOfTheDay'

const props = defineProps<{
  items: MediaSummaryDto[]
  selected: string[]
  selectionMode: boolean
  loading: boolean
  hasMore: boolean
  /** Intestazione per ogni anno di scatto ("Accadde oggi"); i media devono arrivare già ordinati per data. */
  sectionsByYear?: boolean
  /** Testo mostrato quando non c'è nessun media e non ce ne sono altri da caricare. */
  emptyText?: string
  /**
   * Una foto per riga, con le sue proporzioni, sotto un'intestazione con il testo dato per ogni media
   * ("Pic of the day": il giorno).
   */
  captions?: Record<string, string>
  /** Attenua i media già in un post (sezione "Social") */
  dimUsed?: boolean
}>()

const emit = defineEmits<{
  open: [mediaId: string]
  toggleSelection: [mediaId: string]
  loadMore: []
}>()

// --- Layout: colonne fisse su mobile, variabili (300px per cella) su desktop ---
// Stesse regole già in uso prima della virtualizzazione, solo spostate qui
// perché ora servono anche per calcolare l'altezza stimata di ogni riga.
const GAP = 1
const MOBILE_BREAKPOINT = 640
const DESKTOP_CELL_TARGET = 300

const scrollEl = ref<HTMLElement | null>(null)
const containerWidth = useElementWidth(scrollEl)

// Con le intestazioni per media (una foto per riga) la colonna non supera SINGLE_COLUMN_MAX px
const SINGLE_COLUMN_MAX = 640

const columns = computed(() => {
  const width = containerWidth.value
  if (props.captions) return 1
  if (width <= 0) return 3
  if (width < MOBILE_BREAKPOINT) return 3
  return Math.max(3, Math.floor((width + GAP) / (DESKTOP_CELL_TARGET + GAP)))
})

const cellSize = computed(() => {
  const width = containerWidth.value
  if (width <= 0 || columns.value <= 0) return 0
  if (props.captions) return Math.min(width, SINGLE_COLUMN_MAX)
  return Math.floor((width - GAP * (columns.value - 1)) / columns.value)
})

// Con una foto per riga la colonna sta al centro, e l'intestazione è allineata alla foto
const columnBox = computed(() => {
  if (!props.captions) return {}
  const offset = Math.max(0, Math.floor((containerWidth.value - cellSize.value) / 2))
  return { left: `${offset}px`, width: `${cellSize.value}px` }
})

/** Altezza della cella: quadrata nella griglia, con le proporzioni della foto quando ce n'è una per riga. */
function cellHeight(item: MediaSummaryDto): number {
  return props.captions ? photoHeight(item, cellSize.value) : cellSize.value
}

const rowHeight = computed(() => cellSize.value + GAP)

// --- Righe: intestazioni e righe di `columns` foto (una per riga con le didascalie) ---
const SECTION_HEIGHT = 44

const rows = computed<GridRow[]>(() =>
  buildRows(props.items, columns.value, {
    sectionsByYear: props.sectionsByYear,
    captions: props.captions,
  }),
)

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
// Righe di altezza nota e fissa (celle sempre quadrate, intestazioni di
// SECTION_HEIGHT), quindi niente misurazione dinamica: estimateSize basta ed è sempre esatto.
const rowVirtualizer = useVirtualizer(
  computed(() => ({
    count: rows.value.length,
    getScrollElement: () => scrollEl.value,
    estimateSize: (index: number) => {
      const row = rows.value[index]
      if (row?.kind === 'header') return SECTION_HEIGHT
      if (props.captions && row?.items[0]) return cellHeight(row.items[0]) + GAP
      return rowHeight.value
    },
    overscan: 6,
  })),
)

// estimateSize cambia quando cambia rowHeight (resize finestra), ma il
// virtualizzatore mette in cache l'altezza già calcolata per le righe già
// viste: senza questo watcher, ridimensionando la finestra le celle si
// adattano in larghezza (legata direttamente a cellSize via style) ma lo
// spazio verticale tra le righe resta quello vecchio. measure() forza lo
// scarto della cache e il ricalcolo con il nuovo estimateSize.
// Con le sezioni per anno, cambiare il numero di colonne sposta le intestazioni
// su altri indici: anche in quel caso le altezze in cache non valgono più.
watch([rowHeight, columns], () => rowVirtualizer.value.measure())
// Con una foto per riga ogni riga ha la sua altezza: se un media sparisce (Cestino) le righe seguenti
// cambiano indice e le altezze in cache non valgono più
watch(
  () => props.items,
  () => {
    if (props.captions) rowVirtualizer.value.measure()
  },
)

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

.gallery-section {
  position: absolute;
  top: 0;
  left: 0;
  width: 100%;
  display: flex;
  align-items: flex-end;
  padding: 0 0.75rem 0.375rem;
  font-size: 1.125rem;
  font-weight: 600;
  color: var(--ui-text-highlighted);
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
  color: var(--ui-text-muted);
}
</style>
