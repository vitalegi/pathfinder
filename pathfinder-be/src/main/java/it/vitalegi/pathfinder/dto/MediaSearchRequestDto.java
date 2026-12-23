package it.vitalegi.pathfinder.dto;

import it.vitalegi.pathfinder.constant.PostFilter;

import it.vitalegi.pathfinder.constant.Kind;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record MediaSearchRequestDto(
        List<TagFilterDto> tagFilters,
        List<Kind> kinds,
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
        Integer pageSize,
        Integer takenMonth, // 1-12, insieme a takenDay: media scattati in quel giorno di qualunque anno (Europe/Rome)
        Integer takenDay,   // 1-31
        Boolean interesting, // true: solo i media segnati come "interessanti" per i social
        PostFilter post      // post per i social in cui compare il media; null = nessun filtro
) {
    public record TagFilterDto(UUID tagId, List<String> values) {
    }
}