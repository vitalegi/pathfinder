package it.vitalegi.pathfinder.resource;

import io.quarkus.security.Authenticated;
import it.vitalegi.pathfinder.dto.AddMediaTagValueRequest;
import it.vitalegi.pathfinder.dto.DeleteMediaTagValueRequest;
import it.vitalegi.pathfinder.dto.MediaSearchRequestDto;
import it.vitalegi.pathfinder.dto.MediaSummaryDto;
import it.vitalegi.pathfinder.dto.PageResponse;
import it.vitalegi.pathfinder.service.DownloadLinkService;
import it.vitalegi.pathfinder.service.MediaDownloadService;
import it.vitalegi.pathfinder.service.MediaService;
import it.vitalegi.pathfinder.service.MediaTagService;
import it.vitalegi.pathfinder.service.PicOfTheDayService;
import it.vitalegi.pathfinder.constant.AppZone;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.StreamingOutput;
import org.eclipse.microprofile.jwt.JsonWebToken;
import org.jboss.logging.Logger;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Path("/media")
public class MediaResource {
    @Inject
    MediaService mediaService;
    @Inject
    DownloadLinkService downloadLinkService;
    @Inject
    MediaDownloadService mediaDownloadService;
    @Inject
    MediaTagService mediaTagService;
    @Inject
    PicOfTheDayService picOfTheDayService;
    @Inject
    JsonWebToken jwt;
    @Inject
    Logger log;

    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @Path("/search")
    @Authenticated
    public PageResponse<MediaSummaryDto> search(MediaSearchRequestDto request) {
        var userId = jwt.getSubject();
        log.infof("Request from %s", userId);
        return mediaService.search(request);
    }

    /** Media del giorno (Europe/Rome); 204 se non c'è nessun media. */
    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Path("/pic-of-the-day")
    @Authenticated
    public Response picOfTheDay() {
        return picOfTheDayService.getPicOfTheDay(LocalDate.now(AppZone.ROME)) //
                .map(media -> Response.ok(media).build()) //
                .orElseGet(() -> Response.noContent().build());
    }

    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @Path("/tag")
    @Authenticated
    public void addTag(AddMediaTagValueRequest request) {
        mediaTagService.addUserTag(request.mediaId(), request.namespace(), request.name(), request.value());
    }

    @DELETE
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @Path("/tag")
    @Authenticated
    public void removeTag(DeleteMediaTagValueRequest request) {
        mediaTagService.removeUserTag(request.mediaId(), request.tagId());
    }

    @POST
    @Path("/download/link")
    @Authenticated
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    public Response createDownloadLink(List<UUID> mediaIds) {
        if (mediaIds == null || mediaIds.isEmpty()) {
            return Response.status(Response.Status.BAD_REQUEST).entity("mediaIds must not be empty").build();
        }

        var link = downloadLinkService.sign(mediaIds);
        String url = "/api/media/download?" + link.toQueryString();
        return Response.ok(Map.of("url", url)).build();
    }

    @GET
    @Path("/download")
    @Produces("application/zip")
    public Response download(@QueryParam("ids") String ids, @QueryParam("expires") long expires, @QueryParam("sig") String signature) {
        List<UUID> mediaIds = downloadLinkService.validate(ids, expires, signature);

        StreamingOutput stream = out -> mediaDownloadService.writeZip(mediaIds, out);

        var filename = LocalDateTime.now().format(DateTimeFormatter.ISO_DATE_TIME) + "_download.zip";
        return Response.ok(stream).header("Content-Disposition", "attachment; filename=\"" + filename + "\"").build();
    }
}
