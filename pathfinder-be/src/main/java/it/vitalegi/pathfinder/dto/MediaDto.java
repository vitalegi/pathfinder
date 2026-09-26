package it.vitalegi.pathfinder.dto;

import it.vitalegi.pathfinder.constant.Kind;

import java.time.Instant;
import java.util.UUID;

public record MediaDto( //
                        UUID mediaId, //
                        String filename, //
                        Kind type, //
                        Double gpsLatitude, //
                        Double gpsLongitude, //
                        Double gpsAltitude, //
                        Instant takenAt, //
                        Integer width, //
                        Integer height, //
                        Long sizeBytes, //
                        Integer durationMilliseconds, //
                        String contentType //
) {
}