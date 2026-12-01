package it.vitalegi.pathfinder.ingestion.metadata;

/** Data di scatto in ISO-8601 con offset, e da dove è stata ricavata ("exif" o "filename"). */
public record TakenAt(String value, String source) {
}
