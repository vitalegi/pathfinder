package it.vitalegi.pathfinder.resource;

import io.quarkus.security.Authenticated;
import it.vitalegi.pathfinder.auth.rbac.Authorization;
import it.vitalegi.pathfinder.auth.rbac.Permission;
import it.vitalegi.pathfinder.dto.CreateSocialPostRequest;
import it.vitalegi.pathfinder.dto.SocialPostDto;
import it.vitalegi.pathfinder.dto.SocialPostSummaryDto;
import it.vitalegi.pathfinder.dto.UpdateSocialPostRequest;
import it.vitalegi.pathfinder.service.SocialPostService;
import jakarta.inject.Inject;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.util.List;
import java.util.UUID;

/** Post per i social (issue #76), solo con il permesso {@link Permission#MANAGE_SOCIAL}. */
@Path("/social/posts")
@Authenticated
@Produces(MediaType.APPLICATION_JSON)
public class SocialPostResource {

    @Inject
    Authorization authorization;
    @Inject
    SocialPostService socialPostService;

    @GET
    public List<SocialPostSummaryDto> list() {
        authorization.require(Permission.MANAGE_SOCIAL);
        return socialPostService.list();
    }

    @GET
    @Path("/{postId}")
    public SocialPostDto get(@PathParam("postId") UUID postId) {
        authorization.require(Permission.MANAGE_SOCIAL);
        return socialPostService.get(postId);
    }

    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    public SocialPostDto create(CreateSocialPostRequest request) {
        authorization.require(Permission.MANAGE_SOCIAL);
        if (request == null) {
            throw new BadRequestException("body is required");
        }
        return socialPostService.create(request);
    }

    @PUT
    @Path("/{postId}")
    @Consumes(MediaType.APPLICATION_JSON)
    public SocialPostDto update(@PathParam("postId") UUID postId, UpdateSocialPostRequest request) {
        authorization.require(Permission.MANAGE_SOCIAL);
        if (request == null) {
            throw new BadRequestException("body is required");
        }
        return socialPostService.update(postId, request);
    }

    /** Aggiunge in fondo al post i media che non ha ancora. */
    @POST
    @Path("/{postId}/media")
    @Consumes(MediaType.APPLICATION_JSON)
    public SocialPostDto addMedia(@PathParam("postId") UUID postId, List<UUID> mediaIds) {
        authorization.require(Permission.MANAGE_SOCIAL);
        if (mediaIds == null || mediaIds.isEmpty()) {
            throw new BadRequestException("mediaIds must not be empty");
        }
        return socialPostService.addMedia(postId, mediaIds);
    }

    @DELETE
    @Path("/{postId}")
    public Response delete(@PathParam("postId") UUID postId) {
        authorization.require(Permission.MANAGE_SOCIAL);
        socialPostService.delete(postId);
        return Response.noContent().build();
    }
}
