import { createRouter, createWebHistory } from 'vue-router'
import HomeView from '../views/HomeView.vue'
import GalleryView from '../views/GalleryView.vue'
import { installAuthGuard } from '@vitalegi/auth-cognito'
import { useAuthStore } from '@/stores/auth'

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    // GalleryView è già nel bundle iniziale tramite HomeView: niente import dinamico
    // Home: galleria con una sessione, landing del login senza (HomeView sceglie)
    {
      path: '/',
      name: 'home',
      component: HomeView,
      meta: { viewKey: 'gallery' },
    },
    // Viewer di un media della galleria (non /media/: è il prefisso del media server): stessa istanza della home, così griglia e scroll restano
    {
      path: '/gallery/:mediaId',
      name: 'gallery-media',
      component: HomeView,
      meta: { requiresAuth: true, viewKey: 'gallery' },
      props: true,
    },
    {
      path: '/on-this-day/:mediaId?',
      name: 'on-this-day',
      component: GalleryView,
      meta: { requiresAuth: true },
      props: (route) => ({ mediaId: route.params.mediaId || undefined, mode: 'onThisDay' }),
    },
    {
      path: '/pics-of-the-day/:mediaId?',
      name: 'pics-of-the-day',
      component: GalleryView,
      meta: { requiresAuth: true },
      props: (route) => ({ mediaId: route.params.mediaId || undefined, mode: 'picsOfTheDay' }),
    },
    {
      path: '/callback',
      name: 'callback',
      component: () => import('../views/CallbackView.vue'),
    },
  ],
})

// Al primo ingresso ripristina la sessione dal cookie di refresh, poi protegge le rotte con
// meta.requiresAuth: senza sessione si apre la landing, che dopo il login riapre la pagina richiesta.
installAuthGuard(router, useAuthStore, {
  redirectTo: (to) => ({ name: 'home', query: { redirect: to.fullPath } }),
})

declare module 'vue-router' {
  interface RouteMeta {
    requiresAuth?: boolean
    /**
     * Chiave dell'istanza della vista (default: nome della rotta). Rotte con la stessa chiave
     * condividono l'istanza: la home e il suo viewer `/gallery/:mediaId`.
     */
    viewKey?: string
  }
}

export default router
