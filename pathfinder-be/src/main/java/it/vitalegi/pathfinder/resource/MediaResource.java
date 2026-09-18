package it.vitalegi.pathfinder.resource;

import io.quarkus.security.Authenticated;
import it.vitalegi.pathfinder.dto.MediaSearchRequestDto;
import it.vitalegi.pathfinder.dto.MediaSummaryDto;
import it.vitalegi.pathfinder.dto.PageResponse;
import it.vitalegi.pathfinder.service.MediaService;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.jwt.JsonWebToken;
import org.jboss.logging.Logger;

@Authenticated
@Path("/media")
public class MediaResource {
    @Inject
    MediaService mediaService;
    @Inject
    JsonWebToken jwt;
    @Inject
    Logger log;

    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @Path("/search")
    public PageResponse<MediaSummaryDto> search(MediaSearchRequestDto request) {
        var userId = jwt.getSubject();
        log.infof("Request from %s", userId);
        return mediaService.search(request);
    }
}
