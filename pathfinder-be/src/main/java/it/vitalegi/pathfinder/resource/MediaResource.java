package it.vitalegi.pathfinder.resource;

import it.vitalegi.pathfinder.entity.MediaEntity;
import it.vitalegi.pathfinder.service.MediaService;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

import java.util.List;

@Path("/media")
public class MediaResource {
    @Inject
    MediaService mediaService;

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    public List<MediaEntity> getMedia() {
        return mediaService.findByContentType("a");
    }
}
