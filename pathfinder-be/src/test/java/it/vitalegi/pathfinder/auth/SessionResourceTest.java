package it.vitalegi.pathfinder.auth;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.security.TestSecurity;
import io.quarkus.test.security.oidc.Claim;
import io.quarkus.test.security.oidc.OidcSecurity;
import it.vitalegi.pathfinder.auth.rbac.Authorization;
import it.vitalegi.pathfinder.auth.rbac.Permission;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
class SessionResourceTest {

    @Test
    void given_noToken_when_readingTheSession_then_unauthorized() {
        given().when().get("/session").then().statusCode(401);
    }

    @Test
    @TestSecurity(user = "admin", roles = {Authorization.ADMIN_GROUP})
    @OidcSecurity(claims = @Claim(key = "sub", value = "admin-sub"))
    void given_anAdmin_when_readingTheSession_then_allPermissionsAreReturned() {
        // when
        var body = given().when().get("/session").then().statusCode(200).extract().jsonPath();

        // then
        assertThat(body.getString("sub")).isEqualTo("admin-sub");
        assertThat(body.getList("permissions", String.class))
                .containsExactlyElementsOf(Arrays.stream(Permission.values()).map(Enum::name).toList());
    }

    @Test
    @TestSecurity(user = "user", roles = {"PATHFINDER_USER"})
    @OidcSecurity(claims = @Claim(key = "sub", value = "user-sub"))
    void given_aReader_when_readingTheSession_then_viewAndDownloadButNotEdit() {
        // when
        var body = given().when().get("/session").then().statusCode(200).extract().jsonPath();

        // then
        assertThat(body.getList("permissions", String.class)).containsExactly("VIEW_MEDIA", "DOWNLOAD_MEDIA");
    }

    @Test
    @TestSecurity(user = "nobody", roles = {})
    @OidcSecurity(claims = @Claim(key = "sub", value = "nobody-sub"))
    void given_aUserWithoutGroups_when_readingTheSession_then_noPermissions() {
        // when
        var body = given().when().get("/session").then().statusCode(200).extract().jsonPath();

        // then
        assertThat(body.getString("sub")).isEqualTo("nobody-sub");
        assertThat(body.getList("permissions", String.class)).isEqualTo(List.of());
    }
}
