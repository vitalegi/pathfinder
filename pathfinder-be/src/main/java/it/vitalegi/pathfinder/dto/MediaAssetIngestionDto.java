package it.vitalegi.pathfinder.dto;

import it.vitalegi.pathfinder.constant.MediaAssetType;
import it.vitalegi.pathfinder.constant.MediaType;

public record MediaAssetIngestionDto(
        MediaAssetType mediaAssetType, //
        MediaType type, //
        Integer width, //
        Integer height, //
        Long sizeBytes, //
        String contentType, //
        String storagePath //
) {

}
