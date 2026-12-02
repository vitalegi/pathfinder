package it.vitalegi.pathfinder.mapper;

import java.util.UUID;

/** Valore di un tag con il media a cui appartiene, per raggruppare i valori per media. */
public record MediaTagValueRow(UUID mediaId, UUID tagId, String value) {
}
