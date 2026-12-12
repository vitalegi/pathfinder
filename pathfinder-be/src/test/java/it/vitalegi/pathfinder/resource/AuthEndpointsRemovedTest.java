package it.vitalegi.pathfinder.resource;

import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;

/** Login, refresh, logout e dati utente sono del servizio condiviso `auth`: il backend non li espone piu'. */
@QuarkusTest
class AuthEndpointsRemovedTest {

    @Test
    void given_sharedAuthService_when_postRefresh_then_notFound() {
        // given / when / then
        given().when().post("/auth/refresh").then().statusCode(404);
    }

    @Test
    void given_sharedAuthService_when_postCallback_then_notFound() {
        // given / when / then
        given().contentType("application/json").body("{\"code\":\"c\",\"codeVerifier\":\"v\"}")
                .when().post("/auth/callback").then().statusCode(404);
    }

    @Test
    void given_sharedAuthService_when_getLogout_then_notFound() {
        // given / when / then
        given().redirects().follow(false).when().get("/auth/logout").then().statusCode(404);
    }
}
