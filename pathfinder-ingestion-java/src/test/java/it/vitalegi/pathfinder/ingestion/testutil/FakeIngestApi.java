package it.vitalegi.pathfinder.ingestion.testutil;

import com.fasterxml.jackson.databind.JsonNode;
import it.vitalegi.pathfinder.ingestion.ingest.IngestApi;

import java.util.ArrayList;
import java.util.List;

public class FakeIngestApi implements IngestApi {

    public final List<JsonNode> payloads = new ArrayList<>();
    public Response response = new Response(true, null);

    @Override
    public Response send(JsonNode payload) {
        payloads.add(payload);
        return response;
    }
}
