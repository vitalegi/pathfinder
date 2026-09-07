package it.vitalegi.pathfinder.dto;

import it.vitalegi.pathfinder.constant.MediaAssetType;
import it.vitalegi.pathfinder.constant.Kind;

import java.util.UUID;

public record MediaAssetDto( //
                             UUID mediaId, //
                             UUID mediaAssetId, //
                             MediaAssetType mediaAssetType, //
                             Kind assetKind, //
                             Integer width, //
                             Integer height, //
                             Long sizeBytes, //
                             String contentType, //
                             String storagePath, //
                             String previewUrl //
) {
}