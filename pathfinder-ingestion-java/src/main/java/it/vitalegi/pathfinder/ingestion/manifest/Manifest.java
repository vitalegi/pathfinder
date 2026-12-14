package it.vitalegi.pathfinder.ingestion.manifest;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import java.util.List;

/**
 * Manifest JSON di un media, salvato in metadata/{sha256}.json e inviato a POST /internal/ingest.
 * I campi che iniziano con "_" servono solo all'ingestion e non vengono inviati al backend.
 * Nomi e ordine dei campi sono quelli dei manifest già caricati (generati dai vecchi script Python): non cambiarli.
 */
@JsonPropertyOrder({"sha256", "sourceFile", "fileName", "mediaType", "gpsLatitude", "gpsLongitude", "gpsAltitude", //
        "width", "height", "fileSize", "durationMilliseconds", "contentType", "takenAt", "mediaAssets", "tags", //
        "pipelineVersion", "_takenAtSource", "_failures", "_readyForIngestion"})
public record Manifest(String sha256, //
                       String sourceFile, //
                       String fileName, //
                       String mediaType, //
                       Double gpsLatitude, //
                       Double gpsLongitude, //
                       Double gpsAltitude, //
                       Integer width, //
                       Integer height, //
                       Long fileSize, //
                       Integer durationMilliseconds, //
                       String contentType, //
                       String takenAt, //
                       List<Asset> mediaAssets, //
                       List<Tag> tags, //
                       int pipelineVersion, //
                       @JsonProperty("_takenAtSource") String takenAtSource, //
                       @JsonProperty("_failures") List<Failure> failures, //
                       @JsonProperty("_readyForIngestion") boolean readyForIngestion) {

    @JsonPropertyOrder({"mediaAssetType", "assetKind", "width", "height", "sizeBytes", "contentType", "storagePath"})
    public record Asset(String mediaAssetType, String assetKind, Integer width, Integer height, Long sizeBytes,
                        String contentType, String storagePath) {
    }

    @JsonPropertyOrder({"source", "namespace", "name", "value"})
    public record Tag(String source, String namespace, String name, String value) {
    }

    public record Failure(String stage, String reason) {
    }

    public Manifest withSourceAndTags(String newSourceFile, String newFileName, List<Tag> newTags) {
        return new Manifest(sha256, newSourceFile, newFileName, mediaType, gpsLatitude, gpsLongitude, gpsAltitude, width, //
                height, fileSize, durationMilliseconds, contentType, takenAt, mediaAssets, newTags, pipelineVersion, //
                takenAtSource, failures, readyForIngestion);
    }
}
