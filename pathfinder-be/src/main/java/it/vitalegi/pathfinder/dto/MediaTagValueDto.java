package it.vitalegi.pathfinder.dto;

import java.util.UUID;

/**
 * Valore di un tag associato a un media, in forma compatta per la search:
 * namespace e name si ricavano da {@code tagId} tramite {@code GET /tags},
 * che il frontend ha già caricato per il pannello dei filtri.
 */
public record MediaTagValueDto(UUID tagId, String value) {
}
