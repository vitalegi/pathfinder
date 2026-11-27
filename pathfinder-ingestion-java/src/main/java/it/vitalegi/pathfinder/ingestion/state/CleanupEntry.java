package it.vitalegi.pathfinder.ingestion.state;

/** Asset di una versione precedente da eliminare dal server, una riga di asset-cleanup.jsonl. */
public record CleanupEntry(String sha256, String storagePath, int fromVersion, String timestamp) {
}
