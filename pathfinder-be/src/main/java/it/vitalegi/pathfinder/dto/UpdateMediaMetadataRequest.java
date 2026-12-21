package it.vitalegi.pathfinder.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Metadati di un media modificati dall'app: sostituiscono data di scatto, posizione e tutti i tag tranne quelli EXIF.
 *
 * @param takenAt obbligatoria
 * @param gps     null = nessuna posizione
 * @param tags    tutti i valori da tenere: per un tag esistente basta {@code tagId}, per uno nuovo
 *                {@code namespace} e {@code name}
 */
public record UpdateMediaMetadataRequest(Instant takenAt, Gps gps, List<TagValue> tags) {

    public record Gps(Double latitude, Double longitude, Double altitude) {
    }

    public record TagValue(UUID tagId, String namespace, String name, String value) {
    }
}
