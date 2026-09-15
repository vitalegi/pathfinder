package it.vitalegi.pathfinder.dto;

import it.vitalegi.pathfinder.constant.Kind;

import java.time.Instant;
import java.util.UUID;

public record AddMediaDto(UUID mediaId, String filename, Kind kind, Double gpsLatitude, Double gpsLongitude,
                          Double gpsAltitude, Instant takenAt, Integer width, Integer height, Long sizeBytes,
                          Integer durationMilliseconds, String contentType, String sha256, Integer pipelineVersion) {
}
