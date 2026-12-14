<script setup lang="ts">
import InstallPrompt from '@/components/InstallPrompt.vue'
</script>

<template>
  <UApp>
    <main class="container">
      <!-- key sulla rotta: galleria e "Accadde oggi" usano lo stesso componente e senza key Vue
           riuserebbe l'istanza (niente onMounted, stato della selezione condiviso). La home e il suo
           viewer /gallery/:mediaId condividono meta.viewKey, quindi la stessa istanza. -->
      <RouterView v-slot="{ Component, route: viewRoute }">
        <component :is="Component" :key="viewRoute.meta.viewKey ?? String(viewRoute.name)" />
      </RouterView>
    </main>

    <InstallPrompt />
  </UApp>
</template>

<style scoped>
.container {
  max-width: 1200px;
  margin: 0 auto;
  padding-top: 1rem;
  text-align: center;
}
</style>
