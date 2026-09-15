package it.vitalegi.pathfinder.dto;

import it.vitalegi.pathfinder.constant.Kind;
import it.vitalegi.pathfinder.constant.MediaAssetType;
import lombok.Builder;

import java.util.UUID;

@Builder
public record AddMediaAssetDto( //
                                UUID mediaAssetId, //
                                UUID mediaId, //
                                MediaAssetType mediaAssetType, //
                                Kind assetKind, //
                                Integer width, //
                                Integer height, //
                                Long sizeBytes, //
                                String contentType, //
                                String storagePath //
) {
}