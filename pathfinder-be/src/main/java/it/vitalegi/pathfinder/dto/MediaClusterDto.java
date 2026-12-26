package it.vitalegi.pathfinder.dto;

/**
 * Gruppo di media sulla mappa: centro (media delle coordinate), numero di media, rettangolo che contiene tutti i
 * media del gruppo (per aprirli in galleria) e copertina (il più recente) solo per i gruppi piccoli.
 */
public record MediaClusterDto(
        double latitude,
        double longitude,
        long count,
        double minLat,
        double maxLat,
        double minLon,
        double maxLon,
        MediaSummaryDto cover
) {
}
