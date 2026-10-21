package it.vitalegi.pathfinder.resource;

import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.security.TestSecurity;
import io.quarkus.test.security.oidc.Claim;
import io.quarkus.test.security.oidc.OidcSecurity;
import io.restassured.http.ContentType;
import it.vitalegi.pathfinder.dto.PageResponse;
import it.vitalegi.pathfinder.dto.SignedDownloadLinkDto;
import it.vitalegi.pathfinder.service.DownloadLinkService;
import it.vitalegi.pathfinder.service.MediaDownloadService;
import it.vitalegi.pathfinder.service.MediaService;
import it.vitalegi.pathfinder.service.MediaTagService;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.io.OutputStream;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;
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
    @TestSecurity(user = "test-user", roles = {})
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
    @TestSecurity(user = "test-user", roles = {})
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
        @TestSecurity(user = "test-user", roles = {})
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
        @TestSecurity(user = "test-user", roles = {})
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