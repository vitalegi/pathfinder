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
import it.vitalegi.pathfinder.service.PicOfTheDayService;
import it.vitalegi.pathfinder.constant.Kind;
import it.vitalegi.pathfinder.dto.MediaSummaryDto;
import it.vitalegi.pathfinder.dto.PicOfTheDayDto;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import it.vitalegi.pathfinder.dto.MediaClusterDto;
import it.vitalegi.pathfinder.dto.MediaMapRequestDto;
import it.vitalegi.pathfinder.service.MediaMapService;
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
    PicOfTheDayService picOfTheDayService;
    @InjectMock
    MediaMapService mediaMapService;

    @Test
    void map_noToken_401() {
        given().contentType(ContentType.JSON).body("{}").when().post("/media/map").then().statusCode(401);

        verify(mediaMapService, never()).clusters(any());
    }

    @Test
    @TestSecurity(user = "test-user", roles = {"OTHER_GROUP"})
    void map_withoutViewMedia_403() {
        given().contentType(ContentType.JSON).body("{}").when().post("/media/map").then().statusCode(403);

        verify(mediaMapService, never()).clusters(any());
    }

    @Test
    @TestSecurity(user = "test-user", roles = {"PATHFINDER_USER"})
    void map_validToken_returnsTheGroups() {
        when(mediaMapService.clusters(any())).thenReturn(List.of(new MediaClusterDto(45.0, 8.0, 3, 44.9, 45.1, 7.9, 8.1, null)));

        var count = given() //
                .contentType(ContentType.JSON) //
                .body("""
                        {"minLat": 40, "maxLat": 50, "minLon": 5, "maxLon": 15, "zoom": 8}
                        """) //
                .when().post("/media/map") //
                .then().statusCode(200) //
                .extract().jsonPath().getInt("[0].count");

        assertEquals(3, count);
        verify(mediaMapService).clusters(eq(new MediaMapRequestDto(null, null, null, null, null, null, 40.0, 50.0, 5.0, 15.0, 8)));
    }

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
    void random_noToken_401() {
        given().when().get("/media/random").then().statusCode(401);

        verify(mediaService, never()).random();
    }

    @Test
    @TestSecurity(user = "test-user", roles = {"PATHFINDER_USER"})
    @OidcSecurity(claims = {@Claim(key = "sub", value = "test-user"), @Claim(key = "email", value = "test@example.com")})
    void random_validToken_returnsTheMedia() {
        var mediaId = UUID.randomUUID();
        when(mediaService.random()).thenReturn(java.util.Optional.of(summary(mediaId)));

        given() //
                .when() //
                .get("/media/random") //
                .then().statusCode(200) //
                .body("mediaId", org.hamcrest.Matchers.equalTo(mediaId.toString()));
    }

    @Test
    @TestSecurity(user = "test-user", roles = {"PATHFINDER_USER"})
    @OidcSecurity(claims = {@Claim(key = "sub", value = "test-user"), @Claim(key = "email", value = "test@example.com")})
    void random_noMedia_204() {
        when(mediaService.random()).thenReturn(java.util.Optional.empty());

        given().when().get("/media/random").then().statusCode(204);
    }

    @Test
    @TestSecurity(user = "test-user", roles = {"PATHFINDER_USER"})
    @OidcSecurity(claims = {@Claim(key = "sub", value = "test-user"), @Claim(key = "email", value = "test@example.com")})
    void byId_validToken_returnsTheMedia() {
        var mediaId = UUID.randomUUID();
        when(mediaService.summary(mediaId)).thenReturn(java.util.Optional.of(summary(mediaId)));

        given() //
                .when() //
                .get("/media/" + mediaId) //
                .then().statusCode(200) //
                .body("mediaId", org.hamcrest.Matchers.equalTo(mediaId.toString()));
    }

    @Test
    @TestSecurity(user = "test-user", roles = {"PATHFINDER_USER"})
    @OidcSecurity(claims = {@Claim(key = "sub", value = "test-user"), @Claim(key = "email", value = "test@example.com")})
    void byId_missingOrInTheTrash_404() {
        var mediaId = UUID.randomUUID();
        when(mediaService.summary(mediaId)).thenReturn(java.util.Optional.empty());

        given().when().get("/media/" + mediaId).then().statusCode(404);
    }

    private static MediaSummaryDto summary(UUID mediaId) {
        return new MediaSummaryDto(mediaId, "a.jpg", Kind.IMAGE, null, null, null, Instant.parse("2024-01-01T00:00:00Z"), 1, 2, 3L, null, "image/jpeg", List.of(), List.of(), null, false, List.of());
    }

    @Test
    void picOfTheDay_noToken_401() {
        given() //
                .when() //
                .get("/media/pic-of-the-day") //
                .then().statusCode(401);

        verify(picOfTheDayService, never()).history(any());
    }

    @Test
    @TestSecurity(user = "test-user", roles = {Authorization.ADMIN_GROUP})
    @OidcSecurity(claims = {@Claim(key = "sub", value = "test-user"), @Claim(key = "email", value = "test@example.com")})
    void picOfTheDay_validToken_returnsTheHistoryUpToTodayInRomeTime() {
        var mediaId = UUID.randomUUID();
        var media = new MediaSummaryDto(mediaId, "a.jpg", Kind.IMAGE, null, null, null, Instant.parse("2024-01-01T00:00:00Z"), 1, 2, 3L, null, "image/jpeg", List.of(), List.of(), null, false, List.of());
        when(picOfTheDayService.history(any())).thenReturn(List.of(new PicOfTheDayDto(LocalDate.parse("2026-12-13"), media)));

        given() //
                .when() //
                .get("/media/pic-of-the-day") //
                .then().statusCode(200) //
                .body("[0].day", org.hamcrest.Matchers.equalTo("2026-12-13")) //
                .body("[0].media.mediaId", org.hamcrest.Matchers.equalTo(mediaId.toString()));

        verify(picOfTheDayService, times(1)).history(LocalDate.now(ZoneId.of("Europe/Rome")));
    }

    @Test
    @TestSecurity(user = "test-user", roles = {Authorization.ADMIN_GROUP})
    @OidcSecurity(claims = {@Claim(key = "sub", value = "test-user"), @Claim(key = "email", value = "test@example.com")})
    void picOfTheDay_noMedia_emptyList() {
        when(picOfTheDayService.history(any())).thenReturn(List.of());

        given() //
                .when() //
                .get("/media/pic-of-the-day") //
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