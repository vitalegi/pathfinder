package it.vitalegi.pathfinder.dto;

import it.vitalegi.pathfinder.constant.Kind;
import it.vitalegi.pathfinder.constant.MediaAssetType;

public record MediaAssetIngestionDto(MediaAssetType mediaAssetType, //
                                     Kind assetKind, //
                                     Integer width, //
                                     Integer height, //
                                     Long sizeBytes, //
                                     String contentType, //
                                     String storagePath) {

}
