import { createRouter, createWebHistory } from 'vue-router'
import HomeView from '../views/HomeView.vue'
import GalleryView from '../views/GalleryView.vue'
import { installAuthGuard } from '@vitalegi/auth-cognito'
import { useAuthStore } from '@/stores/auth'
import { useSessionStore, type Permission } from '@/stores/session'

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
      path: '/pic-of-the-day/:mediaId?',
      name: 'pic-of-the-day',
      component: GalleryView,
      meta: { requiresAuth: true },
      props: (route) => ({ mediaId: route.params.mediaId || undefined, mode: 'picOfTheDay' }),
    },
    // Vecchia sezione "Pics of the day" (12 media al giorno): i link salvati aprono la nuova
    {
      path: '/pics-of-the-day/:mediaId?',
      redirect: (to) => ({ name: 'pic-of-the-day', params: to.params }),
    },
    {
      path: '/lucky/:mediaId?',
      name: 'lucky',
      component: GalleryView,
      meta: { requiresAuth: true },
      props: (route) => ({ mediaId: route.params.mediaId || undefined, mode: 'lucky' }),
    },
    // Social (issue #76): media "interessanti" per i post, solo con il permesso MANAGE_SOCIAL
    {
      path: '/map',
      name: 'map',
      component: () => import('../views/MapView.vue'),
      meta: { requiresAuth: true },
    },
    {
      path: '/social/:mediaId?',
      name: 'social',
      component: GalleryView,
      meta: { requiresAuth: true, permission: 'MANAGE_SOCIAL' },
      props: (route) => ({ mediaId: route.params.mediaId || undefined, mode: 'social' }),
    },
    {
      path: '/social/posts',
      name: 'social-posts',
      component: () => import('../views/SocialPostsView.vue'),
      meta: { requiresAuth: true, permission: 'MANAGE_SOCIAL' },
    },
    {
      path: '/social/posts/:postId/:mediaId?',
      name: 'social-post',
      component: () => import('../views/SocialPostView.vue'),
      meta: { requiresAuth: true, permission: 'MANAGE_SOCIAL', viewKey: 'social-post' },
      props: (route) => ({
        postId: route.params.postId,
        mediaId: route.params.mediaId || undefined,
      }),
    },
    // Cestino: solo con il permesso DELETE_MEDIA
    {
      path: '/trash/:mediaId?',
      name: 'trash',
      component: GalleryView,
      meta: { requiresAuth: true, permission: 'DELETE_MEDIA' },
      props: (route) => ({ mediaId: route.params.mediaId || undefined, mode: 'trash' }),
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
  if (!session.can('VIEW_MEDIA')) return { name: 'no-access' }
  // Sezioni riservate (es. il Cestino): senza il permesso si torna alla galleria
  if (to.meta.permission && !session.can(to.meta.permission)) return { name: 'home' }
  return true
})

declare module 'vue-router' {
  interface RouteMeta {
    requiresAuth?: boolean
    /** Permesso richiesto oltre a VIEW_MEDIA; senza si torna alla galleria */
    permission?: Permission
    /**
     * Chiave dell'istanza della vista (default: nome della rotta). Rotte con la stessa chiave
     * condividono l'istanza: la home e il suo viewer `/gallery/:mediaId`.
     */
    viewKey?: string
  }
}

export default router
