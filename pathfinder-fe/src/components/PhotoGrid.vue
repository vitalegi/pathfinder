<template>
  <div class="gallery">

    <div v-for="photo in photos" :key="photo" :id="`photo-${encodeURIComponent(photo)}`" class="photo-wrapper"
      @click="onClick(photo)" @contextmenu.prevent="emit('toggleSelection', photo)" @touchstart="startLongPress(photo)"
      @touchend="cancelLongPress" @touchmove="cancelLongPress">
      <img :src="photo" class="photo" alt="">

      <div v-if="selected.length > 0" class="check" @click.stop="emit('toggleSelection', photo)">
        {{ selected ? selectionIndex(photo) : '○' }}
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
const props = defineProps<{
  photos: string[]
  selected: Array<string>
}>()

const emit = defineEmits<{
  open: [url: string]
  toggleSelection: [url: string]
}>()

let timer: number | null = null
let longPressTriggered = false

function startLongPress(url: string) {
  longPressTriggered = false

  timer = window.setTimeout(() => {
    longPressTriggered = true
    emit('toggleSelection', url)
  }, 500)
}

function cancelLongPress() {
  if (timer) {
    clearTimeout(timer)
    timer = null
  }
}

function onClick(url: string) {
  if (longPressTriggered) {
    longPressTriggered = false
    return
  }

  emit('open', url)
}
function selectionIndex(url: string) {
  const index = props.selected.indexOf(url)
  return index >= 0 ? index + 1 : null
}
</script>


<style scoped>
.gallery {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 4px;
}

.photo-wrapper {
  position: relative;
}

.photo {
  width: 100%;
  aspect-ratio: 1;
  object-fit: cover;
  display: block;
}

.check {
  position: absolute;
  top: 8px;
  right: 8px;

  width: 28px;
  height: 28px;

  border-radius: 50%;
  background: white;

  display: flex;
  justify-content: center;
  align-items: center;

  font-weight: bold;
  cursor: pointer;
}
</style>
