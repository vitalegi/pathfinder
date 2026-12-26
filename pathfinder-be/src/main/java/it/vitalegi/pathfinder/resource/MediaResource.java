package it.vitalegi.pathfinder.resource;

import io.quarkus.security.Authenticated;
import it.vitalegi.pathfinder.auth.rbac.Authorization;
import it.vitalegi.pathfinder.auth.rbac.Permission;
import it.vitalegi.pathfinder.dto.MediaClusterDto;
import it.vitalegi.pathfinder.dto.MediaMapRequestDto;
import it.vitalegi.pathfinder.dto.AddMediaTagValueRequest;
import it.vitalegi.pathfinder.dto.DeleteMediaTagValueRequest;
import it.vitalegi.pathfinder.dto.MediaSearchRequestDto;
import it.vitalegi.pathfinder.dto.MediaSummaryDto;
import it.vitalegi.pathfinder.dto.PageResponse;
import it.vitalegi.pathfinder.dto.PicOfTheDayDto;
import it.vitalegi.pathfinder.dto.UpdateMediaMetadataRequest;
import it.vitalegi.pathfinder.service.MediaMapService;
import it.vitalegi.pathfinder.service.DownloadLinkService;
import it.vitalegi.pathfinder.service.MediaDownloadService;
import it.vitalegi.pathfinder.service.MediaService;
import it.vitalegi.pathfinder.service.MediaTagService;
import it.vitalegi.pathfinder.service.MediaMetadataService;
import it.vitalegi.pathfinder.service.MediaTrashService;
import it.vitalegi.pathfinder.service.MediaInterestingService;
import it.vitalegi.pathfinder.service.PicOfTheDayService;
import it.vitalegi.pathfinder.constant.AppZone;
import jakarta.inject.Inject;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.StreamingOutput;
import org.eclipse.microprofile.jwt.JsonWebToken;
import org.jboss.logging.Logger;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Path("/media")
public class MediaResource {
    @Inject
    MediaMapService mediaMapService;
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
    MediaTrashService mediaTrashService;
    @Inject
    MediaInterestingService mediaInterestingService;
    @Inject
    MediaMetadataService mediaMetadataService;
    @Inject
    Authorization authorization;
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
        authorization.require(Permission.VIEW_MEDIA);
        var userId = jwt.getSubject();
        log.infof("Request from %s", userId);
        return mediaService.search(request);
    }

    /** Mappa dei media (issue #67): al massimo 50 gruppi dei media nell'area visibile, con i filtri della galleria. */
    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @Path("/map")
    @Authenticated
    public List<MediaClusterDto> map(MediaMapRequestDto request) {
        authorization.require(Permission.VIEW_MEDIA);
        return mediaMapService.clusters(request);
    }

    /** Un media al giorno (Europe/Rome) per l'ultimo anno, dal più recente; vuota se non c'è nessun media. */
    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Path("/pic-of-the-day")
    @Authenticated
    public List<PicOfTheDayDto> picOfTheDay() {
        authorization.require(Permission.VIEW_MEDIA);
        return picOfTheDayService.history(LocalDate.now(AppZone.ROME));
    }

    /** "Mi sento fortunato": un media a caso fuori dal Cestino; 204 se non ce ne sono. */
    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Path("/random")
    @Authenticated
    public Response random() {
        authorization.require(Permission.VIEW_MEDIA);
        return mediaService.random().map(media -> Response.ok(media).build()).orElseGet(() -> Response.noContent().build());
    }

    /** Un media per id (es. il link di un media di "Mi sento fortunato"); 404 se non esiste o è nel Cestino. */
    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Path("/{mediaId: [0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}}")
    @Authenticated
    public MediaSummaryDto byId(@PathParam("mediaId") UUID mediaId) {
        authorization.require(Permission.VIEW_MEDIA);
        return mediaService.summary(mediaId).orElseThrow(NotFoundException::new);
    }

    /** Data di scatto, posizione e tag (tranne EXIF) modificati dall'app; risponde con il media aggiornato. */
    @PUT
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @Path("/{mediaId}/metadata")
    @Authenticated
    public MediaSummaryDto updateMetadata(@PathParam("mediaId") UUID mediaId, UpdateMediaMetadataRequest request) {
        authorization.require(Permission.EDIT_MEDIA);
        return mediaMetadataService.update(mediaId, request);
    }

    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @Path("/tag")
    @Authenticated
    public void addTag(AddMediaTagValueRequest request) {
        authorization.require(Permission.EDIT_MEDIA);
        mediaTagService.addUserTag(request.mediaId(), request.namespace(), request.name(), request.value());
    }

    @DELETE
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @Path("/tag")
    @Authenticated
    public void removeTag(DeleteMediaTagValueRequest request) {
        authorization.require(Permission.EDIT_MEDIA);
        mediaTagService.removeUserTag(request.mediaId(), request.tagId());
    }

    /** Social: segna i media come "interessanti". */
    @POST
    @Path("/interesting/add")
    @Authenticated
    @Consumes(MediaType.APPLICATION_JSON)
    public Response markInteresting(List<UUID> mediaIds) {
        authorization.require(Permission.MANAGE_SOCIAL);
        requireIds(mediaIds);
        mediaInterestingService.mark(mediaIds);
        return Response.noContent().build();
    }

    /** Social: toglie il segno "interessante". */
    @POST
    @Path("/interesting/remove")
    @Authenticated
    @Consumes(MediaType.APPLICATION_JSON)
    public Response unmarkInteresting(List<UUID> mediaIds) {
        authorization.require(Permission.MANAGE_SOCIAL);
        requireIds(mediaIds);
        mediaInterestingService.unmark(mediaIds);
        return Response.noContent().build();
    }

    /** Sposta i media nel Cestino. */
    @POST
    @Path("/delete")
    @Authenticated
    @Consumes(MediaType.APPLICATION_JSON)
    public Response delete(List<UUID> mediaIds) {
        authorization.require(Permission.DELETE_MEDIA);
        requireIds(mediaIds);
        mediaTrashService.delete(mediaIds);
        return Response.noContent().build();
    }

    /** Toglie i media dal Cestino. */
    @POST
    @Path("/restore")
    @Authenticated
    @Consumes(MediaType.APPLICATION_JSON)
    public Response restore(List<UUID> mediaIds) {
        authorization.require(Permission.DELETE_MEDIA);
        requireIds(mediaIds);
        mediaTrashService.restore(mediaIds);
        return Response.noContent().build();
    }

    /** Elimina definitivamente i media indicati che sono nel Cestino. */
    @POST
    @Path("/purge")
    @Authenticated
    @Consumes(MediaType.APPLICATION_JSON)
    public Response purge(List<UUID> mediaIds) {
        authorization.require(Permission.DELETE_MEDIA);
        requireIds(mediaIds);
        mediaTrashService.purge(mediaIds);
        return Response.noContent().build();
    }

    /** Media nel Cestino, dall'ultimo eliminato ({@code deletedAt} valorizzato). */
    @GET
    @Path("/trash")
    @Authenticated
    @Produces(MediaType.APPLICATION_JSON)
    public PageResponse<MediaSummaryDto> trash(@QueryParam("cursor") String cursor, @QueryParam("pageSize") Integer pageSize) {
        authorization.require(Permission.DELETE_MEDIA);
        return mediaTrashService.trash(cursor, pageSize);
    }

    private static void requireIds(List<UUID> mediaIds) {
        if (mediaIds == null || mediaIds.isEmpty()) {
            throw new BadRequestException("mediaIds must not be empty");
        }
    }

    @POST
    @Path("/download/link")
    @Authenticated
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    public Response createDownloadLink(List<UUID> mediaIds) {
        authorization.require(Permission.DOWNLOAD_MEDIA);
        if (mediaIds == null || mediaIds.isEmpty()) {
            return Response.status(Response.Status.BAD_REQUEST).entity("mediaIds must not be empty").build();
        }

        var link = downloadLinkService.sign(mediaIds);
        String url = "/api/media/download?" + link.toQueryString();
        return Response.ok(Map.of("url", url)).build();
    }

    /**
     * Un solo media: il file così com'è; più media: uno zip. Senza token: vale la firma del link, che si ottiene solo
     * con {@link Permission#DOWNLOAD_MEDIA}.
     */
    @GET
    @Path("/download")
    public Response download(@QueryParam("ids") String ids, @QueryParam("expires") long expires, @QueryParam("sig") String signature) {
        List<UUID> mediaIds = downloadLinkService.validate(ids, expires, signature);
        if (mediaIds.size() == 1) {
            var file = mediaDownloadService.singleFile(mediaIds.get(0));
            return Response.ok(file.path().toFile(), file.contentType()) //
                    .header("Content-Disposition", contentDisposition(file.filename())).build();
        }

        StreamingOutput stream = out -> mediaDownloadService.writeZip(mediaIds, out);

        var filename = LocalDateTime.now().format(DateTimeFormatter.ISO_DATE_TIME) + "_download.zip";
        return Response.ok(stream, "application/zip").header("Content-Disposition", "attachment; filename=\"" + filename + "\"").build();
    }

    /** filename ASCII per tutti i browser, filename* (RFC 6266) con il nome originale se ha altri caratteri. */
    static String contentDisposition(String filename) {
        String ascii = filename.replaceAll("[^\\x20-\\x7E]", "_").replace("\"", "_").replace("\\", "_");
        if (ascii.equals(filename)) {
            return "attachment; filename=\"" + ascii + "\"";
        }
        String encoded = URLEncoder.encode(filename, StandardCharsets.UTF_8).replace("+", "%20");
        return "attachment; filename=\"" + ascii + "\"; filename*=UTF-8''" + encoded;
    }
}
