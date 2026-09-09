<script setup lang="ts">
const props = defineProps<{
  photo: string,
  selected: string[]
}>()

const emit = defineEmits<{
  close: []
  toggleSelection: []
}>()

function selectionIndex(url: string) {
  const index = props.selected.indexOf(url)
  return index >= 0 ? index + 1 : null
}
</script>

<template>
  <div class="viewer">
    <div class="check" @click.stop="emit('toggleSelection')">
      {{ selected ? selectionIndex(photo) : '○' }}
    </div>

    <img :src="photo" class="photo" @click="emit('close')" alt="">
  </div>
</template>

<style scoped>
.viewer {
  position: relative;
}

.photo {
  width: 100%;
  display: block;
  cursor: pointer;
}

.check {
  position: fixed;
  top: 20px;
  right: 20px;

  width: 36px;
  height: 36px;

  border-radius: 50%;
  background: white;

  display: flex;
  justify-content: center;
  align-items: center;

  font-size: 20px;
  font-weight: bold;

  z-index: 1000;
  cursor: pointer;
}
</style>
