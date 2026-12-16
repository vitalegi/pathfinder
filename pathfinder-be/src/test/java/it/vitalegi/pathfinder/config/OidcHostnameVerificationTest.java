package it.vitalegi.pathfinder.config;

import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import org.junit.jupiter.api.Test;

import java.util.Base64;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Quarkus imposta `io.netty.handler.ssl.defaultEndpointVerificationAlgorithm=NONE` (log "Default SSL endpoint
 * verification has been disabled"): e' solo il default di Netty, ogni client decide da se'. Questi test provano che
 * le chiamate in uscita del backend (chiavi pubbliche del provider OIDC) controllano il nome dell'host.
 */
class OidcHostnameVerificationTest {

    static String fakeToken() {
        Base64.Encoder b64 = Base64.getUrlEncoder().withoutPadding();
        String header = b64.encodeToString("{\"alg\":\"RS256\",\"kid\":\"k1\"}".getBytes());
        String payload = b64.encodeToString("{\"sub\":\"u\"}".getBytes());
        return header + "." + payload + "." + b64.encodeToString("sig".getBytes());
    }

    public static class Profile implements QuarkusTestProfile {
    }

    public static class WrongHostResource extends TlsServerResource {
        @Override
        protected String san() {
            return "dns:other.example";
        }
    }

    public static class RightHostResource extends TlsServerResource {
        @Override
        protected String san() {
            return "dns:localhost";
        }
    }

    @QuarkusTest
    @TestProfile(Profile.class)
    @QuarkusTestResource(value = WrongHostResource.class, restrictToAnnotatedClass = true)
    static class GivenCertificateForAnotherHost {

        @Test
        void given_certificateForAnotherHost_when_tokenNeedsKeys_then_serverIsNeverReached() {
            // given / when
            int status = given().header("Authorization", "Bearer " + fakeToken()).get("/tags").statusCode();

            // then
            assertThat(status).isGreaterThanOrEqualTo(400);
            assertThat(TlsServerResource.REQUESTS.get()).isZero();
        }
    }

    @QuarkusTest
    @TestProfile(Profile.class)
    @QuarkusTestResource(value = RightHostResource.class, restrictToAnnotatedClass = true)
    static class GivenCertificateForTheHost {

        @Test
        void given_certificateForTheHost_when_tokenNeedsKeys_then_serverIsReached() {
            // given / when
            given().header("Authorization", "Bearer " + fakeToken()).get("/tags").statusCode();

            // then
            assertThat(TlsServerResource.REQUESTS.get()).isPositive();
        }
    }
}
