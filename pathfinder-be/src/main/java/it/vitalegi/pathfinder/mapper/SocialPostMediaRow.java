package it.vitalegi.pathfinder.mapper;

import java.util.UUID;

/** Media di un post nella sua posizione; {@code deleted} è vero se il media è nel Cestino. */
public record SocialPostMediaRow(UUID mediaId, Integer position, Boolean deleted) {
}
