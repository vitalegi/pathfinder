package it.vitalegi.pathfinder.dto;

import it.vitalegi.pathfinder.constant.MediaTagValueType;

import java.util.UUID;

public record MediaTagDto( //
                           UUID mediaTagId, //
                           UUID mediaId, //
                           MediaTagValueType entrySource, //
                           UUID tagId, //
                           String namespace, //
                           String name, //
                           String value) {
}