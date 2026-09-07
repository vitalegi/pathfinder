package it.vitalegi.pathfinder.dto;

import it.vitalegi.pathfinder.constant.Kind;

import java.time.Instant;
import java.util.List;

public record MediaIngestionDto(String sourceFile, //
                                Kind mediaType, //
                                Instant takenAt, //
                                Double gpsLatitude, //
                                Double gpsLongitude, //
                                Double gpsAltitude, //
                                String contentType, //
                                Integer width, //
                                Integer height, //
                                Long fileSize, //
                                Integer durationMilliseconds, //
                                String fileName, //
                                String sha256, //
                                Integer pipelineVersion, //
                                List<MediaAssetIngestionDto> mediaAssets, //
                                List<MediaTagIngestionDto> tags) {
}