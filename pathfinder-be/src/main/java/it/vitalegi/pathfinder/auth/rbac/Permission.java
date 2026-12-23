package it.vitalegi.pathfinder.auth.rbac;

/** Permessi per funzionalità. Chi ha quali permessi lo decide la configurazione (vedi {@link RbacConfig}). */
public enum Permission {
    /** Ricerca dei media, pics of the day e tag per i filtri: senza questo permesso non si vede nessun media. */
    VIEW_MEDIA,
    /** Link di download degli originali (uno o più media). */
    DOWNLOAD_MEDIA,
    /** Aggiunta e rimozione dei tag inseriti dall'utente. */
    EDIT_MEDIA,
    /** Eliminazione dei media, Cestino, ripristino ed eliminazione definitiva. */
    DELETE_MEDIA,
    /** Contenuti social: media "interessanti" (e in seguito i post da pubblicare). */
    MANAGE_SOCIAL
}
