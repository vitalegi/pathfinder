package it.vitalegi.pathfinder.ingestion.ingest;

/** Caricamento di un media già preparato, identificato dal suo sha256. */
public interface Uploader {

    /** @return true se il media risulta caricato alla versione corrente */
    boolean upload(String sha256);
}
