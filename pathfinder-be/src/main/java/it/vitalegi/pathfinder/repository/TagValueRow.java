package it.vitalegi.pathfinder.repository;

import it.vitalegi.pathfinder.constant.TagSourceType;

import java.util.UUID;

public record TagValueRow(String namespace, UUID tagId, String name, TagSourceType source, String value) {
}