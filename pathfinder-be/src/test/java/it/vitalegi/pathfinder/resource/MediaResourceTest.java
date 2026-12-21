package it.vitalegi.pathfinder.resource;

import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.security.TestSecurity;
import it.vitalegi.pathfinder.auth.rbac.Authorization;
import io.quarkus.test.security.oidc.Claim;
import io.quarkus.test.security.oidc.OidcSecurity;
import io.restassured.http.ContentType;
import it.vitalegi.pathfinder.dto.PageResponse;
import it.vitalegi.pathfinder.dto.SignedDownloadLinkDto;
import it.vitalegi.pathfinder.service.DownloadLinkService;
import it.vitalegi.pathfinder.service.MediaDownloadService;
import it.vitalegi.pathfinder.service.MediaService;
import it.vitalegi.pathfinder.service.MediaTagService;
import it.vitalegi.pathfinder.service.PicsOfTheDayService;
import it.vitalegi.pathfinder.constant.Kind;
import it.vitalegi.pathfinder.dto.MediaSummaryDto;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;


@QuarkusTest
class MediaResourceTest {
    @InjectMock
    MediaService mediaService;
    @InjectMock
    MediaTagService mediaTagService;
    @InjectMock
    DownloadLinkService downloadLinkService;
    @InjectMock
    MediaDownloadService mediaDownloadService;
    @InjectMock
    PicsOfTheDayService picsOfTheDayService;

    @Test
    void search_noToken_401() {
        given() //
                .contentType(ContentType.JSON) //
                .body("""
                        {}
                        """) //
                .when() //
                .post("/media/search") //
                .then().statusCode(401);

        verify(mediaService, never()).search(any());
    }

    @Test
    @TestSecurity(user = "test-user", roles = {Authorization.ADMIN_GROUP})
    @OidcSecurity(claims = {@Claim(key = "sub", value = "test-user"), @Claim(key = "email", value = "test@example.com")})
    void search_validToken_200() {
        when(mediaService.search(any())).thenReturn(new PageResponse<>(List.of(), "xxx"));

        given() //
                .contentType(ContentType.JSON) //
                .body("""
                        {}
                        """) //
                .when() //
                .post("/media/search") //
                .then().statusCode(200);
    }

    @Test
    void picsOfTheDay_noToken_401() {
        given() //
                .when() //
                .get("/media/pics-of-the-day") //
                .then().statusCode(401);

        verify(picsOfTheDayService, never()).getPicsOfTheDay(any());
    }

    @Test
    @TestSecurity(user = "test-user", roles = {Authorization.ADMIN_GROUP})
    @OidcSecurity(claims = {@Claim(key = "sub", value = "test-user"), @Claim(key = "email", value = "test@example.com")})
    void picsOfTheDay_validToken_returnsTodaysMediaInRomeTime() {
        var mediaId = UUID.randomUUID();
        var media = new MediaSummaryDto(mediaId, "a.jpg", Kind.IMAGE, null, null, null, Instant.parse("2024-01-01T00:00:00Z"), 1, 2, 3L, null, "image/jpeg", List.of(), List.of(), null);
        when(picsOfTheDayService.getPicsOfTheDay(any())).thenReturn(List.of(media));

        given() //
                .when() //
                .get("/media/pics-of-the-day") //
                .then().statusCode(200) //
                .body("[0].mediaId", org.hamcrest.Matchers.equalTo(mediaId.toString()));

        verify(picsOfTheDayService, times(1)).getPicsOfTheDay(LocalDate.now(ZoneId.of("Europe/Rome")));
    }

    @Test
    @TestSecurity(user = "test-user", roles = {Authorization.ADMIN_GROUP})
    @OidcSecurity(claims = {@Claim(key = "sub", value = "test-user"), @Claim(key = "email", value = "test@example.com")})
    void picsOfTheDay_noMedia_emptyList() {
        when(picsOfTheDayService.getPicsOfTheDay(any())).thenReturn(List.of());

        given() //
                .when() //
                .get("/media/pics-of-the-day") //
                .then().statusCode(200) //
                .body("size()", org.hamcrest.Matchers.equalTo(0));
    }

    @Test
    void createDownloadLink_noToken_401() {
        given() //
                .contentType(ContentType.JSON) //
                .body("""
                        {}
                        """) //
                .when() //
                .post("/media/download/link") //
                .then().statusCode(401);

        verify(downloadLinkService, never()).sign(any());
    }

    @Test
    @TestSecurity(user = "test-user", roles = {Authorization.ADMIN_GROUP})
    @OidcSecurity(claims = {@Claim(key = "sub", value = "test-user"), @Claim(key = "email", value = "test@example.com")})
    void createDownloadLink_validToken_200() {
        when(downloadLinkService.sign(any())).thenReturn(new SignedDownloadLinkDto("ids", 1L, "signature"));

        given() //
                .contentType(ContentType.JSON) //
                .body("""
                        ["418d864a-73ab-4297-9ccc-db9bd694d74f", "c6ef10cf-1328-40fa-9920-1a091aab029c"]
                        """) //
                .when() //
                .post("/media/download/link") //
                .then().statusCode(200);
        verify(downloadLinkService, times(1)).sign(any());
    }

    @Test
    void download_validToken() {
        var ids = List.of(UUID.randomUUID(), UUID.randomUUID());
        when(downloadLinkService.validate("1,2", 1L, "sign")).thenReturn(ids);

        given() //
                .when() //
                .queryParams(Map.of("ids", "1,2", "expires", "1", "sig", "sign")) //
                .get("/media/download") //
                .then().statusCode(200);
        verify(mediaDownloadService, times(1)).writeZip(eq(ids), any(OutputStream.class));
    }

    @Test
    void download_singleMedia_sendsTheFileWithoutZip(@TempDir Path dir) throws Exception {
        var id = UUID.randomUUID();
        var file = Files.writeString(dir.resolve("abc.jpg"), "contenuto");
        when(downloadLinkService.validate("1", 1L, "sign")).thenReturn(List.of(id));
        when(mediaDownloadService.singleFile(id)).thenReturn(new MediaDownloadService.DownloadFile(file, "IMG_1.jpg", "image/jpeg"));

        var body = given() //
                .when() //
                .queryParams(Map.of("ids", "1", "expires", "1", "sig", "sign")) //
                .get("/media/download") //
                .then().statusCode(200) //
                .contentType("image/jpeg") //
                .header("Content-Disposition", "attachment; filename=\"IMG_1.jpg\"") //
                .extract().asString();
        assertEquals("contenuto", body);
        verify(mediaDownloadService, never()).writeZip(any(), any(OutputStream.class));
    }

    @Nested
    class MediaTagAdd {
        @Test
        void noToken_401() {
            given() //
                    .contentType(ContentType.JSON) //
                    .body("""
                            {}
                            """) //
                    .when() //
                    .post("/media/tag") //
                    .then().statusCode(401);

            verify(mediaTagService, never()).addUserTag(any(), any(), any(), any());
        }

        @Test
        @TestSecurity(user = "test-user", roles = {Authorization.ADMIN_GROUP})
        @OidcSecurity(claims = {@Claim(key = "sub", value = "test-user"), @Claim(key = "email", value = "test@example.com")})
        void validToken_200() {
            given() //
                    .contentType(ContentType.JSON) //
                    .body("""
                            {
                                "mediaId": "c21c77e5-576b-4bcc-805c-26c5ef4cd814",
                                "namespace": "ns",
                                "name": "name",
                                "value": "val"
                            }
                            """) //
                    .when() //
                    .post("/media/tag") //
                    .then().statusCode(204);
            verify(mediaTagService, times(1)).addUserTag(UUID.fromString("c21c77e5-576b-4bcc-805c-26c5ef4cd814"), "ns", "name", "val");
        }
    }

    @Nested
    class MediaTagDelete {
        @Test
        void noToken_401() {
            given() //
                    .contentType(ContentType.JSON) //
                    .body("""
                            {}
                            """) //
                    .when() //
                    .delete("/media/tag") //
                    .then().statusCode(401);

            verify(mediaTagService, never()).removeUserTag(any(), any());
        }

        @Test
        @TestSecurity(user = "test-user", roles = {Authorization.ADMIN_GROUP})
        @OidcSecurity(claims = {@Claim(key = "sub", value = "test-user"), @Claim(key = "email", value = "test@example.com")})
        void validToken_200() {
            given() //
                    .contentType(ContentType.JSON) //
                    .body("""
                            {
                                "mediaId": "c21c77e5-576b-4bcc-805c-26c5ef4cd814",
                                "tagId": "d6921a5c-73c3-462c-99ad-648c136851b5"
                            }
                            """) //
                    .when() //
                    .delete("/media/tag") //
                    .then().statusCode(204);
            verify(mediaTagService, times(1)).removeUserTag(UUID.fromString("c21c77e5-576b-4bcc-805c-26c5ef4cd814"), UUID.fromString("d6921a5c-73c3-462c-99ad-648c136851b5"));
        }
    }
}