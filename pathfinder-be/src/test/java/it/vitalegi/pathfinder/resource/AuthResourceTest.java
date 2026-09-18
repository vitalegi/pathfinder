package it.vitalegi.pathfinder.resource;

import io.quarkus.test.InjectMock;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.oidc.server.OidcWiremockTestResource;
import io.restassured.http.ContentType;
import it.vitalegi.pathfinder.client.CognitoOAuthClient;
import it.vitalegi.pathfinder.client.TokenResponse;
import it.vitalegi.pathfinder.dto.CallbackRequest;
import jakarta.ws.rs.WebApplicationException;
import org.eclipse.microprofile.rest.client.inject.RestClient;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static io.restassured.matcher.RestAssuredMatchers.detailedCookie;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@QuarkusTest
@QuarkusTestResource(OidcWiremockTestResource.class)
class AuthResourceTest {

    @InjectMock
    @RestClient
    CognitoOAuthClient oauthClient;

    @Test
    void callback_scambiaCodeERitornaTokenSettandoCookie() {
        var tokenResponse = new TokenResponse("access-123", "id-123", "refresh-123", 3600, "Bearer");
        when(oauthClient.exchangeToken(any())).thenReturn(tokenResponse);

        given().contentType(ContentType.JSON) //
                .body(new CallbackRequest("auth-code", "verifier-xyz")) //
                .when() //
                .post("/auth/callback") //
                .then() //
                .statusCode(200) //
                .body("access_token", equalTo("access-123")) //
                .body("id_token", equalTo("id-123")) //
                .cookie("refresh_token", detailedCookie().value("refresh-123").httpOnly(true).secured(true));
    }

    @Test
    void callback_seCognitoRifiutaIlCode_ritorna401() {
        when(oauthClient.exchangeToken(any())).thenThrow(new WebApplicationException(400));

        given() //
                .contentType(ContentType.JSON) //
                .body(new CallbackRequest("code-invalido", "verifier-xyz")) //
                .when() //
                .post("/auth/callback") //
                .then() //
                .statusCode(401); //
    }

    @Test
    void refresh_senzaCookie_ritorna401() {
        given() //
                .when() //
                .post("/auth/refresh") //
                .then() //
                .statusCode(401); //
    }

    @Test
    void refresh_conCookieValido_ritornaNuovoAccessToken() {
        var tokenResponse = new TokenResponse("new-access", "new-id", null, 3600, "Bearer");
        when(oauthClient.exchangeToken(any())).thenReturn(tokenResponse);

        given() //
                .cookie("refresh_token", "refresh-123") //
                .when() //
                .post("/auth/refresh") //
                .then() //
                .statusCode(200) //
                .body("access_token", equalTo("new-access"));
    }

    @Test
    void logout_scadeCookieERedirigeACognito() {
        given() //
                .redirects().follow(false) //
                .when() //
                .get("/auth/logout") //
                .then() //
                .statusCode(303) //
                .header("Location", containsString("/logout?client_id=")) //
                .cookie("refresh_token", detailedCookie().maxAge(0));
    }

    @Test
    void me_senzaToken_ritorna401() {
        given() //
                .when() //
                .get("/auth/me") //
                .then() //
                .statusCode(401);
    }
}