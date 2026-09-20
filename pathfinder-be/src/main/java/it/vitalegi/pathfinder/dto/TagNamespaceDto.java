package it.vitalegi.pathfinder.dto;

import java.util.List;

public record TagNamespaceDto(String namespace, List<TagDto> tags) {}