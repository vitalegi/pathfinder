package it.vitalegi.pathfinder.dto;

import it.vitalegi.pathfinder.constant.MediaType;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record MediaSearchRequestDto(
        List<TagFilterDto> tagFilters,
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
        Double maxLon,
        String sortDir,     // "asc" | "desc", default "desc"
        String cursor,
        Integer pageSize
) {
    public record TagFilterDto(UUID tagId, List<String> values) {
    }
}