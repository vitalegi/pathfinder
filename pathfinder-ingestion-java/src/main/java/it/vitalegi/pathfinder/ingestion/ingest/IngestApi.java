package it.vitalegi.pathfinder.ingestion.ingest;

import com.fasterxml.jackson.databind.JsonNode;

/** POST /internal/ingest del backend. */
public interface IngestApi {

    Response send(JsonNode payload);

    record Response(boolean ok, String error) {
    }
}
