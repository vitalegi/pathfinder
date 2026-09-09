<script setup lang="ts">
import { ref } from 'vue'
import Menubar from 'primevue/menubar'

const items = ref([
  {
    label: 'Home',
    url: '/'
  },
  {
    label: 'Gallery',
    url: '/gallery'
  },
  {
    label: 'About',
    url: '/about'
  }
])
</script>

<template>
  <Menubar :model="items" />

  <main class="container">
    <RouterView />
  </main>
</template>

<style scoped>
.container {
  max-width: 1200px;
  margin: 0 auto;
  padding-top: 2rem;
  text-align: center;
}
</style>
