package it.vitalegi.pathfinder.dto;

import it.vitalegi.pathfinder.constant.MediaTagValueType;

import java.util.UUID;

public record AddMediaTagValueDto(UUID mediaTagId, UUID mediaId, UUID tagId, MediaTagValueType entrySource,
                                  String value) {
}