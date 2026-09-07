package it.vitalegi.pathfinder.dto;

import it.vitalegi.pathfinder.constant.TagSourceType;

public record MediaTagIngestionDto(String namespace, String name, String value, TagSourceType source) {
}