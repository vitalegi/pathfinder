package it.vitalegi.pathfinder.resource;

import io.quarkus.security.Authenticated;
import it.vitalegi.pathfinder.auth.rbac.Authorization;
import it.vitalegi.pathfinder.auth.rbac.Permission;
import it.vitalegi.pathfinder.dto.TagNamespaceDto;
import it.vitalegi.pathfinder.service.TagService;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

import java.util.List;

@Authenticated
@Path("/tags")
public class TagResource {
    @Inject
    TagService tagService;
    @Inject
    Authorization authorization;

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Path("")
    public List<TagNamespaceDto> tags() {
        authorization.require(Permission.VIEW_MEDIA);
        return tagService.getTagFilters();
    }
}
