package it.vitalegi.pathfinder.resource;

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

@Path("/media")
public class MediaResource {
    @Inject
    MediaService mediaService;

    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @Path("/search")
    public PageResponse<MediaSummaryDto> search(MediaSearchRequestDto request) {
        return mediaService.search(request);
    }
}
