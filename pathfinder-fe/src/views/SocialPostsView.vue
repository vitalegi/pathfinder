<template>
  <div class="posts-page">
    <GalleryToolbar
      :selection-mode="false"
      :show-filters="false"
      :selectable="false"
      title="Social"
    />
    <SocialTabs />

    <p v-if="store.error" class="empty">{{ store.error }}</p>
    <p v-else-if="store.loaded && store.posts.length === 0" class="empty">
      Nessun post: seleziona dei media negli Interessanti o in galleria e scegli "Aggiungi a un
      post".
    </p>
    <div v-else class="groups">
      <section v-for="group in groups" :key="group.status" class="group" data-test="post-group">
        <h2 class="group-title">{{ group.label }}</h2>
        <div class="cards">
          <RouterLink
            v-for="post in group.posts"
            :key="post.postId"
            :to="{ name: 'social-post', params: { postId: post.postId } }"
            class="card"
            :data-test="`post-card-${post.postId}`"
          >
            <div class="cover">
              <img v-if="cover(post)" :src="cover(post)" :alt="post.title" />
              <UIcon v-else name="i-lucide-image-off" class="cover-empty" />
            </div>
            <p class="card-title">{{ post.title }}</p>
            <p class="card-meta">
              {{ post.mediaCount }} media<template v-if="post.publishDate">
                · {{ formatPostDate(post.publishDate) }}</template
              >
            </p>
          </RouterLink>
        </div>
      </section>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted } from 'vue'
import GalleryToolbar from '@/components/GalleryToolbar.vue'
import SocialTabs from '@/components/SocialTabs.vue'
import { useSocialPostsStore } from '@/stores/socialPosts'
import { pickAsset } from '@/types/media'
import type { SocialPostSummaryDto } from '@/types/media'
import { formatPostDate, groupPostsByStatus } from '@/utils/socialPosts'

/** Sezione "Social", scheda "Post": card con copertina, numero di media e data, raggruppate per stato. */
const store = useSocialPostsStore()
const groups = computed(() => groupPostsByStatus(store.posts))

function cover(post: SocialPostSummaryDto): string | undefined {
  return post.cover ? pickAsset(post.cover, ['THUMB_LARGE', 'PREVIEW'])?.url : undefined
}

// Si rilegge a ogni apertura: è un elenco breve
onMounted(() => store.load())
</script>

<style scoped>
.posts-page {
  min-height: 100dvh;
  background: var(--ui-bg);
}

.groups {
  text-align: left;
  max-width: 1100px;
  margin: 0 auto;
  padding: 0.75rem;
}

.group + .group {
  margin-top: 1.5rem;
}

.group-title {
  margin-bottom: 0.5rem;
  font-weight: 600;
  color: var(--ui-text-highlighted);
}

.cards {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(9.5rem, 1fr));
  gap: 0.75rem;
}

.card {
  display: block;
  min-width: 0;
}

.cover {
  display: flex;
  align-items: center;
  justify-content: center;
  aspect-ratio: 4 / 5;
  overflow: hidden;
  border-radius: 0.5rem;
  background: var(--ui-bg-muted);
}

.cover img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.cover-empty {
  width: 2rem;
  height: 2rem;
  color: var(--ui-text-muted);
}

.card-title {
  margin-top: 0.375rem;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-weight: 600;
  color: var(--ui-text-highlighted);
}

.card-meta {
  font-size: 0.8125rem;
  color: var(--ui-text-muted);
}

.empty {
  padding: 2rem 1rem;
  text-align: center;
  color: var(--ui-text-muted);
}
</style>
