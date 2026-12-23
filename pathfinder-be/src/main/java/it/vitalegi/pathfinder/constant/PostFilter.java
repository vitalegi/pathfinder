package it.vitalegi.pathfinder.constant;

/** Filtro della ricerca sui post per i social in cui compare un media. */
public enum PostFilter {
    /** In almeno un post, in qualsiasi stato */
    IN_POST,
    /** In almeno un post pubblicato */
    PUBLISHED,
    /** In nessun post pubblicato */
    NEVER_PUBLISHED
}
