package it.vitalegi.pathfinder.dto;

import it.vitalegi.pathfinder.constant.Kind;
import it.vitalegi.pathfinder.constant.PostFilter;

import java.time.Instant;
import java.util.List;

/**
 * Mappa dei media: filtri della galleria, area visibile (obbligatoria, senza attraversare l'antimeridiano) e zoom
 * della mappa (0-22, come MapLibre), da cui dipende la grandezza dei gruppi.
 */
public record MediaMapRequestDto(
        List<MediaSearchRequestDto.TagFilterDto> tagFilters,
        List<Kind> kinds,
        Instant takenAfter,
        Instant takenBefore,
        Boolean interesting,
        PostFilter post,
        Double minLat,
        Double maxLat,
        Double minLon,
        Double maxLon,
        Integer zoom
) {
}
