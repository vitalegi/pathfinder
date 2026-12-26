package it.vitalegi.pathfinder.mapper;

import java.time.Instant;
import java.util.UUID;

/** Una cella della griglia della mappa (coordinate di Mercatore divise per la grandezza della cella). */
public record MediaMapCellRow(
        long cx,
        long cy,
        long count,
        double sumLat,
        double sumLon,
        double minLat,
        double maxLat,
        double minLon,
        double maxLon,
        UUID coverMediaId,
        Instant coverTakenAt
) {
}
