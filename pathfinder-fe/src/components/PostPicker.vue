<script setup lang="ts">
import { computed } from 'vue'
import type { SocialPostSummaryDto } from '@/types/media'
import { POST_STATUS_LABEL } from '@/utils/socialPosts'

const props = defineProps<{
  open: boolean
  /** Media scelti */
  count: number
  posts: SocialPostSummaryDto[]
  /** Quanti dei media scelti sono già usciti in un post pubblicato */
  publishedCount: number
  /** Post da cui si è aperta la galleria con "+": va in cima */
  preferredPostId?: string
  /** Operazione in corso */
  loading?: boolean
}>()

const emit = defineEmits<{
  'update:open': [value: boolean]
  create: []
  add: [postId: string]
}>()

// Prima il post da cui si arriva, poi bozze e da pubblicare, i pubblicati in fondo
const ordered = computed(() => {
  const rank = (p: SocialPostSummaryDto) =>
    p.postId === props.preferredPostId ? 0 : p.status === 'PUBLISHED' ? 2 : 1
  return [...props.posts].sort((a, b) => rank(a) - rank(b))
})

const title = computed(() =>
  props.count === 1 ? 'Aggiungi il media a un post' : `Aggiungi ${props.count} media a un post`,
)

const warning = computed(() =>
  props.publishedCount === 1
    ? '1 dei media scelti è già stato pubblicato'
    : `${props.publishedCount} dei media scelti sono già stati pubblicati`,
)
</script>

<template>
  <UModal :open="open" :title="title" @update:open="(value: boolean) => emit('update:open', value)">
    <template #body>
      <p v-if="publishedCount > 0" class="warning" data-test="published-warning">
        <UIcon name="i-lucide-triangle-alert" />
        {{ warning }}
      </p>
      <UButton
        data-test="new-post"
        icon="i-lucide-plus"
        label="Nuovo post"
        block
        :loading="loading"
        @click="emit('create')"
      />
      <ul v-if="ordered.length > 0" class="posts">
        <li v-for="post in ordered" :key="post.postId">
          <UButton
            :data-test="`post-${post.postId}`"
            color="neutral"
            variant="ghost"
            block
            class="post"
            :disabled="loading"
            @click="emit('add', post.postId)"
          >
            <span class="post-title">{{ post.title }}</span>
            <span class="post-meta">
              {{ POST_STATUS_LABEL[post.status] }} · {{ post.mediaCount }} media
            </span>
          </UButton>
        </li>
      </ul>
    </template>
  </UModal>
</template>

<style scoped>
.warning {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  margin-bottom: 0.75rem;
  color: var(--ui-warning);
  font-size: 0.875rem;
}

.posts {
  margin-top: 0.75rem;
  display: flex;
  flex-direction: column;
  gap: 0.125rem;
}

.post {
  justify-content: space-between;
}

.post-title {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  color: var(--ui-text-highlighted);
}

.post-meta {
  flex-shrink: 0;
  font-size: 0.75rem;
  color: var(--ui-text-muted);
}
</style>
