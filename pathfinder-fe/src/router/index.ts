import { createRouter, createWebHistory } from 'vue-router'
import HomeView from '../views/HomeView.vue'
import { installAuthGuard } from '@vitalegi/auth-cognito'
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
      meta: { requiresAuth: true, ownToolbar: true },
      props: true,
    },
    {
      path: '/on-this-day/:mediaId?',
      name: 'on-this-day',
      component: () => import('../views/GalleryView.vue'),
      meta: { requiresAuth: true, ownToolbar: true },
      props: (route) => ({ mediaId: route.params.mediaId || undefined, mode: 'onThisDay' }),
    },
    {
      path: '/pics-of-the-day/:mediaId?',
      name: 'pics-of-the-day',
      component: () => import('../views/GalleryView.vue'),
      meta: { requiresAuth: true, ownToolbar: true },
      props: (route) => ({ mediaId: route.params.mediaId || undefined, mode: 'picsOfTheDay' }),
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

// Al primo ingresso ripristina la sessione dal cookie di refresh, poi protegge le rotte con
// meta.requiresAuth (senza sessione → home).
installAuthGuard(router, useAuthStore)

declare module 'vue-router' {
  interface RouteMeta {
    requiresAuth?: boolean
    /** La pagina ha una toolbar propria: App.vue non mostra la barra generica. */
    ownToolbar?: boolean
  }
}

export default router
