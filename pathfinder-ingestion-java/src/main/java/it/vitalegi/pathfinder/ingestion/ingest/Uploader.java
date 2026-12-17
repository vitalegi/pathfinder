package it.vitalegi.pathfinder.ingestion.ingest;

/** Caricamento di un media già preparato, identificato dal suo sha256. */
@FunctionalInterface
public interface Uploader {

    IngestionService.Outcome upload(String sha256);
}
