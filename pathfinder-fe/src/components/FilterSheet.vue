<template>
  <Drawer
    :visible="visible"
    @update:visible="(v: boolean) => emit('update:visible', v)"
    position="top"
    header="Filtri"
    style="height: auto; max-height: 80vh"
  >
    <div class="filter-section">
      <h4 class="filter-title">Ordina per data</h4>
      <SelectButton
        v-model="draftSortDir"
        :options="sortOptions"
        option-label="label"
        option-value="value"
        :allow-empty="false"
      />
    </div>

    <div class="filter-section">
      <h4 class="filter-title">Tipo di media</h4>
      <label key="kind-image" class="tag-value">
        <Checkbox v-model="draftKind" value="IMAGE" />
        <span>Foto</span>
      </label>
      <label key="kind-video" class="tag-value">
        <Checkbox v-model="draftKind" value="VIDEO" />
        <span>Video</span>
      </label>
    </div>

    <div class="filter-section">
      <h4 class="filter-title">Tag</h4>
      <p v-if="tagsStore.loading" class="filter-hint">Caricamento tag…</p>
      <p v-else-if="tagsStore.error" class="filter-hint">{{ tagsStore.error }}</p>
      <p v-else-if="tagsStore.namespaces.length === 0" class="filter-hint">
        Nessun tag disponibile
      </p>
      <Accordion v-else multiple v-model:value="activePanels">
        <AccordionPanel
          v-for="ns in tagsStore.namespaces"
          :key="ns.namespace"
          :value="ns.namespace"
        >
          <AccordionHeader>{{ ns.namespace }}</AccordionHeader>
          <AccordionContent>
            <div v-for="tag in ns.tags" :key="tag.tagId" class="tag-group">
              <div class="tag-name">{{ tag.name }}</div>
              <div class="tag-values">
                <label v-for="value in tag.values" :key="value" class="tag-value">
                  <Checkbox
                    :model-value="isChecked(tag.tagId, value)"
                    binary
                    @update:model-value="() => toggleValue(tag.tagId, value)"
                  />
                  <span>{{ value }}</span>
                </label>
              </div>
            </div>
          </AccordionContent>
        </AccordionPanel>
      </Accordion>
    </div>

    <template #footer>
      <div class="filter-actions">
        <Button label="Azzera" severity="secondary" text @click="resetDraft" />
        <Button label="Applica" @click="applyFilters" />
      </div>
    </template>
  </Drawer>
</template>

<script setup lang="ts">
import { ref, watch } from 'vue'
import Drawer from 'primevue/drawer'
import Button from 'primevue/button'
import Checkbox from 'primevue/checkbox'
import SelectButton from 'primevue/selectbutton'
import Accordion from 'primevue/accordion'
import AccordionPanel from 'primevue/accordionpanel'
import AccordionHeader from 'primevue/accordionheader'
import AccordionContent from 'primevue/accordioncontent'
import { useTagsStore } from '@/stores/tags'
import type { Kind, TagFilterDto } from '@/types/media'

const props = defineProps<{
  visible: boolean
  tagFilters: TagFilterDto[]
  sortDir: 'asc' | 'desc'
  kind: Kind[]
}>()

const emit = defineEmits<{
  'update:visible': [value: boolean]
  apply: [payload: { tagFilters: TagFilterDto[]; sortDir: 'asc' | 'desc'; kind: Kind[] }]
}>()

const tagsStore = useTagsStore()

const sortOptions = [
  { label: 'Più recenti prima', value: 'desc' },
  { label: 'Più vecchie prima', value: 'asc' },
]

const draftSortDir = ref<'asc' | 'desc'>(props.sortDir)
const draftKind = ref<Kind[]>(props.kind)
// draft dei filtri tag come Map<tagId, Set<value>> per lookup rapido nei checkbox
const draftSelection = ref<Map<string, Set<string>>>(new Map())
// Pannelli aperti dell'accordion: ref stabile, popolato una volta al caricamento
// dei tag. Non va ricalcolato ad ogni render (es. su ogni click sui checkbox),
// altrimenti l'Accordion riceverebbe una nuova reference come :value e
// richiuderebbe i pannelli che l'utente ha aperto/chiuso manualmente.
const activePanels = ref<string[]>([])

function cloneFromProps() {
  draftSortDir.value = props.sortDir
  draftKind.value = props.kind
  const map = new Map<string, Set<string>>()
  for (const filter of props.tagFilters) map.set(filter.tagId, new Set(filter.values))
  draftSelection.value = map
}

// Ogni apertura riparte dai filtri correnti dello store, non da quelli
// dell'apertura precedente (che potrebbero essere stati annullati).
watch(
  () => props.visible,
  (visible) => {
    if (visible) {
      cloneFromProps()
      void tagsStore.fetchTags()
    }
  },
)

// Appena i tag sono disponibili (primo caricamento), apre tutti i namespace
// di default. Non si riesegue sui click successivi perché namespaces cambia
// solo quando arrivano nuovi dati dal backend, non ad ogni interazione.
watch(
  () => tagsStore.namespaces,
  (namespaces) => {
    if (activePanels.value.length === 0) {
      activePanels.value = namespaces.map((ns) => ns.namespace)
    }
  },
)

function isChecked(tagId: string, value: string): boolean {
  return draftSelection.value.get(tagId)?.has(value) ?? false
}

function toggleValue(tagId: string, value: string) {
  const map = new Map(draftSelection.value)
  const set = new Set(map.get(tagId) ?? [])
  if (set.has(value)) set.delete(value)
  else set.add(value)
  if (set.size > 0) map.set(tagId, set)
  else map.delete(tagId)
  draftSelection.value = map
}

function resetDraft() {
  draftSelection.value = new Map()
  draftSortDir.value = 'desc'
  draftKind.value = []
}

function applyFilters() {
  const tagFilters: TagFilterDto[] = []
  for (const [tagId, values] of draftSelection.value) {
    if (values.size > 0) tagFilters.push({ tagId, values: [...values] })
  }
  emit('apply', { tagFilters, sortDir: draftSortDir.value, kind: draftKind.value })
  emit('update:visible', false)
}
</script>

<style scoped>
.filter-section {
  padding: 0 0 1rem;
}

.filter-title {
  margin: 0.5rem 0;
}

.filter-hint {
  color: #6b7280;
  margin: 0;
}

.tag-group {
  margin-bottom: 0.75rem;
}

.tag-name {
  font-weight: 600;
  margin-bottom: 0.25rem;
}

.tag-values {
  display: flex;
  flex-wrap: wrap;
  gap: 0.75rem;
}

.tag-value {
  display: flex;
  align-items: center;
  gap: 0.35rem;
  cursor: pointer;
}

.filter-actions {
  display: flex;
  justify-content: flex-end;
  gap: 0.5rem;
  width: 100%;
}
</style>
