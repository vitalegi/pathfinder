package it.vitalegi.pathfinder.dto;

import java.util.UUID;

public record DeleteMediaTagValueRequest(UUID mediaId, UUID tagId) {
}
