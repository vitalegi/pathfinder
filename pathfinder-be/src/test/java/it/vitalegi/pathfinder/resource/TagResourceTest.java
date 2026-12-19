package it.vitalegi.pathfinder.resource;

import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.security.TestSecurity;
import it.vitalegi.pathfinder.auth.rbac.Authorization;
import io.quarkus.test.security.oidc.Claim;
import io.quarkus.test.security.oidc.OidcSecurity;
import io.restassured.http.ContentType;
import it.vitalegi.pathfinder.service.TagService;
import org.junit.jupiter.api.Test;

import java.util.List;

import static io.restassured.RestAssured.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;


@QuarkusTest
class TagResourceTest {
    @InjectMock
    TagService tagService;

    @Test
    void tags_noToken_returns401() {
        given() //
                .contentType(ContentType.JSON) //
                .when() //
                .get("/tags") //
                .then().statusCode(401);

        verify(tagService, never()).getTagFilters();
    }

    @Test
    @TestSecurity(user = "test-user", roles = {Authorization.ADMIN_GROUP})
    @OidcSecurity(claims = {@Claim(key = "sub", value = "test-user"), @Claim(key = "email", value = "test@example.com")})
    void tags_validToken_returns200() {
        when(tagService.getTagFilters()).thenReturn(List.of());

        given() //
                .contentType(ContentType.JSON) //
                .when() //
                .get("/tags") //
                .then().statusCode(200);
        verify(tagService, times(1)).getTagFilters();
    }

}