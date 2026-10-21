package it.vitalegi.pathfinder.dto;

import java.util.UUID;

public record AddMediaTagValueRequest(UUID mediaId, String namespace, String name, String value) {
}
