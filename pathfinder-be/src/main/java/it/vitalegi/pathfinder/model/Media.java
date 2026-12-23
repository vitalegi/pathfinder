package it.vitalegi.pathfinder.model;

import it.vitalegi.pathfinder.constant.Kind;

import java.time.Instant;
import java.util.UUID;

/** Riga completa della tabella {@code media}; {@code deletedAt} è valorizzato per i media nel Cestino;
 * {@code takenAtEdited} e {@code gpsEdited} indicano i campi modificati dall'app, che l'ingestion non riscrive;
 * {@code interestingAt} è valorizzato per i media segnati come "interessanti" per i social. */
public record Media(UUID mediaId, String filename, Kind kind, Double gpsLatitude, Double gpsLongitude,
                    Double gpsAltitude, Integer width, Integer height, Long sizeBytes, Integer durationMilliseconds,
                    String contentType, Instant takenAt, Instant createDate, Instant lastUpdated, String sha256,
                    Integer pipelineVersion, Instant deletedAt, Boolean takenAtEdited, Boolean gpsEdited,
                    Instant interestingAt) {
}
