import { createRouter, createWebHistory } from 'vue-router'
import HomeView from '../views/HomeView.vue'
import GalleryView from '../views/GalleryView.vue'
import { installAuthGuard } from '@vitalegi/auth-cognito'
import { useAuthStore } from '@/stores/auth'
import { useSessionStore } from '@/stores/session'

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
    // Utente autenticato ma senza il permesso di vedere i media (nessun gruppo Cognito di pathfinder)
    {
      path: '/no-access',
      name: 'no-access',
      component: () => import('../views/NoAccessView.vue'),
      meta: { requiresAuth: true },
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

// Dopo la guard della sessione: chi è autenticato ma non può vedere i media (VIEW_MEDIA) va su /no-access,
// sia dalla home sia dalle sezioni della galleria. Il backend risponderebbe comunque 403.
router.beforeEach(async (to) => {
  const needsMedia = to.meta.requiresAuth || to.name === 'home'
  if (to.name === 'no-access' || !needsMedia || !useAuthStore().isAuthenticated) return true

  const session = useSessionStore()
  await session.load()
  return session.can('VIEW_MEDIA') ? true : { name: 'no-access' }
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
