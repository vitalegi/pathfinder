package it.vitalegi.pathfinder.dto;

import it.vitalegi.pathfinder.constant.MediaType;

import java.time.Instant;
import java.util.List;

public record MediaIngestionDto(String sourceFile, //
                                MediaType mediaType, //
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
                                List<MediaAssetIngestionDto> mediaAssets, //
                                List<MediaTagIngestionDto> tags) {
}