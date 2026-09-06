package it.vitalegi.pathfinder.model;

import it.vitalegi.pathfinder.constant.MediaType;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record MediaSearchCriteria(
        List<TagFilter> tagFilters,   // tagGroupCount = tagFilters.size()
        MediaType type,
        Instant takenAfter,
        Instant takenBefore,
        Integer minWidth,
        Integer maxWidth,
        Integer minHeight,
        Integer maxHeight,
        Double minLat,
        Double maxLat,
        Double minLon,
        Double maxLon
) {
    public record TagFilter(UUID tagId, List<String> values) {
    }
}