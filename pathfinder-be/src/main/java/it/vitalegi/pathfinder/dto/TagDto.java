package it.vitalegi.pathfinder.dto;

import it.vitalegi.pathfinder.constant.TagSourceType;

import java.util.List;
import java.util.UUID;

public record TagDto(UUID tagId, String name, TagSourceType source, List<String> values) {
}