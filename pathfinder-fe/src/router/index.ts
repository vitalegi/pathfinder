import { createRouter, createWebHistory } from 'vue-router'
import HomeView from '../views/HomeView.vue'
import { useAuthStore } from '@/stores/auth'

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    {
      path: '/',
      name: 'home',
      component: HomeView,
    },
    {
      path: '/about',
      name: 'about',
      // route level code-splitting
      // this generates a separate chunk (About.[hash].js) for this route
      // which is lazy-loaded when the route is visited.
      component: () => import('../views/AboutView.vue'),
    },
    {
      path: '/gallery/:mediaId?',
      name: 'gallery',
      component: () => import('../views/GalleryView.vue'),
      meta: { requiresAuth: true },
      props: true,
    },
    {
      path: '/callback',
      name: 'callback',
      component: () => import('../views/CallbackView.vue'),
    },
    {
      path: '/session-expired',
      name: 'session-expired',
      component: () => import('../views/SessionExpiredView.vue'),
    },
  ],
})

let bootstrapPromise: Promise<boolean> | null = null

router.beforeEach(async (to) => {
  const auth = useAuthStore()

  // Il bootstrap in main.ts è fire-and-forget: qui aspettiamo che finisca
  // prima di decidere, altrimenti il primo guard rischia di leggere uno
  // stato non ancora aggiornato. auth.refresh() ha già coalescing, quindi
  // chiamarlo di nuovo qui non genera una seconda richiesta se è già
  // in corso quella lanciata da main.ts.
  if (!bootstrapPromise) {
    bootstrapPromise = auth.refresh()
  }
  await bootstrapPromise

  if (to.meta.requiresAuth && !auth.isAuthenticated) {
    return { name: 'home' }
  }
})

export default router
