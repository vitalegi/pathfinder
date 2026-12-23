<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'

// Schede della sezione "Social": i media "interessanti" e i post
const route = useRoute()
const onPosts = computed(() => String(route.name ?? '').startsWith('social-post'))
</script>

<template>
  <nav class="social-tabs" aria-label="Social">
    <RouterLink :to="{ name: 'social' }" class="tab" :class="{ active: !onPosts }">
      Interessanti
    </RouterLink>
    <RouterLink :to="{ name: 'social-posts' }" class="tab" :class="{ active: onPosts }">
      Post
    </RouterLink>
  </nav>
</template>

<style scoped>
.social-tabs {
  display: flex;
  gap: 0.25rem;
  padding: 0 0.5rem;
  background: var(--ui-bg);
  border-bottom: 1px solid var(--ui-border);
}

.tab {
  padding: 0.5rem 0.75rem;
  font-size: 0.875rem;
  color: var(--ui-text-muted);
  border-bottom: 2px solid transparent;
}

.tab.active {
  color: var(--ui-primary);
  border-bottom-color: var(--ui-primary);
  font-weight: 600;
}
</style>
