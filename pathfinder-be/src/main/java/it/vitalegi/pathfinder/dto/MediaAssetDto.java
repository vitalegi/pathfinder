package it.vitalegi.pathfinder.dto;

import it.vitalegi.pathfinder.constant.MediaAssetType;
import it.vitalegi.pathfinder.constant.MediaType;

import java.util.UUID;

public record MediaAssetDto( //
                             UUID mediaId, //
                             UUID mediaAssetId, //
                             MediaAssetType mediaAssetType, //
                             MediaType type, //
                             Integer width, //
                             Integer height, //
                             Long sizeBytes, //
                             String contentType, //
                             String storagePath, //
                             String previewUrl //
) {
}