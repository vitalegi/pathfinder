package it.vitalegi.pathfinder.ingestion.ingest;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import it.vitalegi.pathfinder.ingestion.Json;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/** Client HTTP del JDK verso l'endpoint di ingest, autenticato con il token statico INGEST_API_KEY. */
public class HttpIngestApi implements IngestApi {

    private final HttpClient client;
    private final URI uri;
    private final String apiKey;

    public HttpIngestApi(String apiUrl, String apiKey) {
        this.client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(30)).build();
        this.uri = URI.create(apiUrl);
        this.apiKey = apiKey;
    }

    @Override
    public Response send(JsonNode payload) {
        String body;
        try {
            body = Json.MAPPER.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            return new Response(false, "manifest non serializzabile: " + e.getMessage());
        }
        var request = HttpRequest.newBuilder(uri) //
                .timeout(Duration.ofSeconds(60)) //
                .header("Authorization", "Bearer " + apiKey) //
                .header("Content-Type", "application/json") //
                .POST(HttpRequest.BodyPublishers.ofString(body)) //
                .build();
        try {
            var response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                return new Response(true, null);
            }
            String text = response.body() == null ? "" : response.body();
            return new Response(false, "HTTP " + response.statusCode() + ": " + (text.length() > 300 ? text.substring(0, 300) : text));
        } catch (IOException e) {
            return new Response(false, "errore di rete: " + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Response(false, "interrotto");
        }
    }
}
