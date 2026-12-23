<template>
  <div class="details">
    <header class="head">
      <h2 class="date">{{ longDate ?? media.filename }}</h2>
      <p v-if="weekdayTime" class="sub">{{ weekdayTime }}</p>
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
    </header>

    <section class="section">
      <h3>File</h3>
      <dl class="grid">
        <div class="wide">
          <dt>Nome</dt>
          <dd>{{ media.filename }}</dd>
        </div>
        <div v-if="dimensions">
          <dt>{{ media.kind === 'VIDEO' ? 'Risoluzione' : 'Dimensioni' }}</dt>
          <dd>{{ dimensions }}</dd>
        </div>
        <div v-if="megapixels && media.kind === 'IMAGE'">
          <dt>Megapixel</dt>
          <dd>{{ megapixels }}</dd>
        </div>
        <div v-if="duration">
          <dt>Durata</dt>
          <dd>{{ duration }}</dd>
        </div>
        <div v-if="size">
          <dt>Peso</dt>
          <dd>{{ size }}</dd>
        </div>
        <div v-if="format">
          <dt>Formato</dt>
          <dd>{{ format }}</dd>
        </div>
      </dl>
    </section>

    <section v-if="history.length > 0" class="section" data-test="post-history">
      <h3>Social</h3>
      <p v-for="line in history" :key="line" class="sub">{{ line }}</p>
    </section>

    <section v-if="mapLink" class="section">
      <h3>Luogo</h3>
      <a class="link" :href="mapLink" target="_blank" rel="noopener noreferrer">{{
        coordinates
      }}</a>
      <p v-if="altitude" class="sub">Altitudine {{ altitude }}</p>
    </section>

    <section v-for="group in groups" :key="group.namespace" class="section">
      <template v-if="group.isAlbum">
        <h3>Album</h3>
        <ul class="chips">
          <li v-for="tag in group.tags" :key="tag.value" class="chip">{{ tag.value }}</li>
        </ul>
      </template>
      <template v-else>
        <h3>{{ group.namespace }}</h3>
        <dl class="grid">
          <div v-for="tag in group.tags" :key="`${tag.tagId}-${tag.value}`">
            <dt>{{ describeTag(tag).label }}</dt>
            <dd>{{ describeTag(tag).value }}</dd>
          </div>
        </dl>
      </template>
    </section>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import type { MediaSummaryDto } from '@/types/media'
import { useSessionStore } from '@/stores/session'
import { postHistory } from '@/utils/socialPosts'
import {
  describeTag,
  formatAltitude,
  formatBytes,
  formatContentType,
  formatCoordinates,
  formatDimensions,
  formatDuration,
  formatLongDate,
  formatMegapixels,
  formatWeekdayTime,
  groupByNamespace,
  isAlbum,
  mapsUrl,
  visibleTags,
  type ResolvedTag,
} from '@/utils/mediaInfo'

const props = defineProps<{
  media: MediaSummaryDto
  tags: ResolvedTag[]
  /** Mostra la matita per modificare data, posizione e tag */
  editable?: boolean
}>()

const emit = defineEmits<{ edit: [] }>()

// Storico nei post per i social, solo per chi li gestisce
const session = useSessionStore()
const history = computed(() => (session.can('MANAGE_SOCIAL') ? postHistory(props.media) : []))

const longDate = computed(() => formatLongDate(props.media.takenAt))
const weekdayTime = computed(() => formatWeekdayTime(props.media.takenAt))
const dimensions = computed(() => formatDimensions(props.media.width, props.media.height))
const megapixels = computed(() => formatMegapixels(props.media.width, props.media.height))
const duration = computed(() =>
  props.media.kind === 'VIDEO' ? formatDuration(props.media.durationMilliseconds) : undefined,
)
const size = computed(() => formatBytes(props.media.sizeBytes))
const format = computed(() => formatContentType(props.media.contentType))
const mapLink = computed(() => mapsUrl(props.media))
const coordinates = computed(() => formatCoordinates(props.media))
const altitude = computed(() => formatAltitude(props.media.gpsAltitude))

const groups = computed(() =>
  groupByNamespace(visibleTags(props.tags)).map((group) => {
    const albumGroup = group.tags.every(isAlbum)
    return { ...group, isAlbum: albumGroup }
  }),
)
</script>

<style scoped>
.details {
  display: flex;
  flex-direction: column;
  gap: 26px;
  color: var(--ui-text-highlighted);
  text-align: left;
}

.head {
  position: relative;
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding-right: 2.5rem;
}

.edit {
  position: absolute;
  top: 0;
  right: 0;
}

.date {
  margin: 0;
  font-size: 26px;
  font-weight: 600;
  line-height: 1.15;
}

.sub {
  margin: 0;
  font-size: 14px;
  color: var(--ui-text-toned);
}

.section {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

h3 {
  margin: 0;
  font-size: 12px;
  font-weight: 600;
  letter-spacing: 0.06em;
  text-transform: uppercase;
  color: var(--ui-text-muted);
}

.grid {
  margin: 0;
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px 20px;
}

.grid div {
  min-width: 0;
}

.grid .wide {
  grid-column: span 2;
}

dt {
  font-size: 12px;
  color: var(--ui-text-muted);
}

dd {
  margin: 0;
  font-size: 15px;
  overflow-wrap: anywhere;
}

.link {
  font-size: 15px;
  color: var(--ui-primary);
  text-decoration: none;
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
  border: 1px solid var(--ui-border-accented);
  font-size: 13px;
}
</style>
