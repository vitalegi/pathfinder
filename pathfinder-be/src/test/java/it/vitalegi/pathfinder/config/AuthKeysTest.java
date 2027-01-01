package it.vitalegi.pathfinder.config;

import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Le chiavi con cui si validano gli access token arrivano dal servizio auth, non dal provider. All'avvio
 * dell'applicazione il servizio e' spento: ogni test lo accende quando serve.
 */
@QuarkusTest
@TestProfile(AuthKeysTest.Profile.class)
@QuarkusTestResource(value = AuthKeysResource.class, restrictToAnnotatedClass = true)
class AuthKeysTest {

    private static final String CLIENT_ID = "pathfinder-test-client";

    public static class Profile implements QuarkusTestProfile {
    }

    @AfterEach
    void authDown() {
        AuthKeysResource.down();
    }

    @Test
    void given_authStartedAfterTheBackend_when_validToken_then_accepted() {
        // given
        AuthKeysResource.up();

        // when
        int status = call(AuthKeysResource.token(AuthKeysResource.ISSUER, CLIENT_ID, "access"));

        // then
        assertThat(status).isEqualTo(200);
    }

    @Test
    void given_authStoppedAfterTheKeysAreKnown_when_validToken_then_stillAccepted() {
        // given
        String token = AuthKeysResource.token(AuthKeysResource.ISSUER, CLIENT_ID, "access");
        AuthKeysResource.up();
        call(token);
        AuthKeysResource.down();

        // when
        int status = call(token);

        // then
        assertThat(status).isEqualTo(200);
    }

    @Test
    void given_tokenOfAnotherApp_when_call_then_unauthorized() {
        // given
        AuthKeysResource.up();

        // when
        int status = call(AuthKeysResource.token(AuthKeysResource.ISSUER, "other-client", "access"));

        // then
        assertThat(status).isEqualTo(401);
    }

    @Test
    void given_idToken_when_call_then_unauthorized() {
        // given
        AuthKeysResource.up();

        // when
        int status = call(AuthKeysResource.token(AuthKeysResource.ISSUER, CLIENT_ID, "id"));

        // then
        assertThat(status).isEqualTo(401);
    }

    @Test
    void given_tokenOfAnotherIssuer_when_call_then_unauthorized() {
        // given
        AuthKeysResource.up();

        // when
        int status = call(AuthKeysResource.token("https://other.invalid/pool", CLIENT_ID, "access"));

        // then
        assertThat(status).isEqualTo(401);
    }

    @Test
    void given_tokenSignedWithAnotherKey_when_call_then_unauthorized() {
        // given
        AuthKeysResource.up();

        // when
        int status = call(AuthKeysResource.forgedToken(CLIENT_ID));

        // then
        assertThat(status).isEqualTo(401);
    }

    private static int call(String token) {
        return given().header("Authorization", "Bearer " + token).get("/session").statusCode();
    }
}
