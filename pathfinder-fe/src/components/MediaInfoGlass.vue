<template>
  <section class="glass" aria-label="Informazioni sul media">
    <div class="head">
      <h2 class="date">{{ longDate ?? media.filename }}</h2>
      <span v-if="weekdayTime" class="time">{{ weekdayTime }}</span>
      <span v-if="duration" class="badge">{{ duration }}</span>
      <UButton
        v-if="editable"
        class="edit"
        color="neutral"
        variant="ghost"
        size="sm"
        icon="i-lucide-pencil"
        aria-label="Modifica informazioni"
        @click="emit('edit')"
      />
    </div>

    <ul v-if="albumList.length > 0" class="chips" aria-label="Album">
      <li v-for="album in albumList" :key="album" class="chip">{{ album }}</li>
    </ul>

    <dl class="stats">
      <div v-if="dimensions">
        <dt>{{ media.kind === 'VIDEO' ? 'Risoluzione' : 'Dimensioni' }}</dt>
        <dd>{{ dimensions }}</dd>
      </div>
      <div v-if="size">
        <dt>File</dt>
        <dd>{{ size }}</dd>
      </div>
      <div v-if="cameraName">
        <dt>Fotocamera</dt>
        <dd>{{ cameraName }}</dd>
      </div>
    </dl>

    <a v-if="mapLink" class="place" :href="mapLink" target="_blank" rel="noopener noreferrer">
      <UIcon name="i-lucide-map-pin" aria-hidden="true" />
      {{ coordinates }}<template v-if="altitude"> · {{ altitude }}</template>
    </a>

    <div class="foot">
      <p class="params">{{ footer }}</p>
      <button v-if="tagCount > 0" type="button" class="all-tags" @click="emit('showAll')">
        {{ tagCount }} tag ›
      </button>
    </div>
  </section>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import type { MediaSummaryDto } from '@/types/media'
import {
  albums,
  camera,
  formatAltitude,
  formatBytes,
  formatContentType,
  formatCoordinates,
  formatDimensions,
  formatDuration,
  formatLongDate,
  formatWeekdayTime,
  mapsUrl,
  shootingParams,
  visibleTags,
  type ResolvedTag,
} from '@/utils/mediaInfo'

const props = defineProps<{
  media: MediaSummaryDto
  tags: ResolvedTag[]
  /** Mostra la matita per modificare data, posizione e tag */
  editable?: boolean
}>()

const emit = defineEmits<{ showAll: []; edit: [] }>()

const longDate = computed(() => formatLongDate(props.media.takenAt))
const weekdayTime = computed(() => formatWeekdayTime(props.media.takenAt))
const duration = computed(() =>
  props.media.kind === 'VIDEO' ? formatDuration(props.media.durationMilliseconds) : undefined,
)
const tagCount = computed(() => visibleTags(props.tags).length)
const albumList = computed(() => albums(props.tags))
const dimensions = computed(() => formatDimensions(props.media.width, props.media.height))
const size = computed(() => formatBytes(props.media.sizeBytes))
const cameraName = computed(() => camera(props.tags))
const mapLink = computed(() => mapsUrl(props.media))
const coordinates = computed(() => formatCoordinates(props.media))
const altitude = computed(() => formatAltitude(props.media.gpsAltitude))
const footer = computed(() =>
  [props.media.filename, formatContentType(props.media.contentType), shootingParams(props.tags)]
    .filter(Boolean)
    .join(' · '),
)
</script>

<style scoped>
.glass {
  position: absolute;
  left: 12px;
  right: 12px;
  bottom: calc(env(safe-area-inset-bottom) + 16px);
  max-width: 480px;
  margin: 0 auto;
  padding: 18px;
  border-radius: 22px;
  background: color-mix(in oklab, var(--ui-bg-elevated) 70%, transparent);
  backdrop-filter: blur(24px);
  -webkit-backdrop-filter: blur(24px);
  border: 1px solid var(--ui-border);
  color: var(--ui-text-highlighted);
  display: flex;
  flex-direction: column;
  gap: 14px;
  z-index: 10;
  text-align: left;
}

.head {
  display: flex;
  align-items: baseline;
  gap: 10px;
}

.edit {
  align-self: center;
  margin-right: -6px;
}

.date {
  margin: 0;
  font-size: 22px;
  font-weight: 600;
  flex: 1 1 auto;
  min-width: 0;
}

.time {
  font-size: 14px;
  color: var(--ui-text-toned);
  white-space: nowrap;
}

.badge {
  align-self: center;
  padding: 3px 8px;
  border-radius: 6px;
  background: var(--ui-bg-accented);
  font-size: 13px;
  font-weight: 600;
}

.chips {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.chip {
  padding: 7px 12px;
  border-radius: 14px;
  background: var(--ui-bg-accented);
  font-size: 13px;
}

.stats {
  margin: 0;
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
}

.stats div {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.stats dt {
  font-size: 12px;
  color: var(--ui-text-muted);
}

.stats dd {
  margin: 0;
  font-size: 14px;
  font-weight: 500;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.place {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 14px;
  color: var(--ui-primary);
  text-decoration: none;
}

.foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  border-top: 1px solid var(--ui-border);
  padding-top: 4px;
}

.params {
  margin: 0;
  font-size: 13px;
  color: var(--ui-text-toned);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  min-width: 0;
}

.all-tags {
  flex-shrink: 0;
  min-height: 44px;
  padding: 0 4px;
  border: 0;
  background: transparent;
  color: var(--ui-primary);
  font: inherit;
  font-size: 13px;
  font-weight: 500;
  cursor: pointer;
}
</style>
