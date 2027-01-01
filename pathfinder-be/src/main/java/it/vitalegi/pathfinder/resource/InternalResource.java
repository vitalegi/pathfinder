package it.vitalegi.pathfinder.resource;

import io.quarkus.security.UnauthorizedException;
import it.vitalegi.pathfinder.dto.MediaIngestionDto;
import it.vitalegi.pathfinder.service.MediaIngestionService;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

@Path("/internal")
public class InternalResource {
    @Inject
    Logger log;

    @ConfigProperty(name = "ingest.api.key")
    String apiKey;

    @Inject
    MediaIngestionService mediaIngestionService;

    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @Path("/ingest")
    public void ingest(@HeaderParam("Authorization") String authorization, MediaIngestionDto mediaIngestionDto) {
        if (!verifyToken(authorization)) {
            throw new UnauthorizedException("Invalid credentials");
        }
        mediaIngestionService.ingest(mediaIngestionDto);
    }

    protected boolean verifyToken(String authorization) {
        if (authorization == null) {
            return false;
        }
        // confronto esatto e a tempo costante
        return MessageDigest.isEqual(("Bearer " + apiKey).getBytes(StandardCharsets.UTF_8), authorization.getBytes(StandardCharsets.UTF_8));
    }
}
