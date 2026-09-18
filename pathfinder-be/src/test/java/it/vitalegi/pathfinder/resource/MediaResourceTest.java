package it.vitalegi.pathfinder.resource;

import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.security.TestSecurity;
import io.quarkus.test.security.oidc.Claim;
import io.quarkus.test.security.oidc.OidcSecurity;
import io.restassured.http.ContentType;
import it.vitalegi.pathfinder.dto.PageResponse;
import it.vitalegi.pathfinder.service.MediaService;
import org.junit.jupiter.api.Test;

import java.util.List;

import static io.restassured.RestAssured.given;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;


@QuarkusTest
class MediaResourceTest {
    @InjectMock
    MediaService mediaService;

    @Test
    void mediaSearch_senzaToken_ritorna401() {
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
    void mediaSearch_conTokenValido_ritorna200() {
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

}