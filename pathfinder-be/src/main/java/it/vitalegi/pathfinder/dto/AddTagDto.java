package it.vitalegi.pathfinder.dto;

import it.vitalegi.pathfinder.constant.TagSourceType;

import java.util.UUID;

public record AddTagDto(UUID tagId, TagSourceType source, String namespace, String name) {
}