package it.vitalegi.pathfinder.resource;

import io.quarkus.security.Authenticated;
import io.quarkus.security.UnauthorizedException;
import io.quarkus.security.identity.SecurityIdentity;
import it.vitalegi.pathfinder.client.TokenResponse;
import it.vitalegi.pathfinder.dto.CallbackRequest;
import it.vitalegi.pathfinder.service.CognitoAuthService;
import it.vitalegi.pathfinder.util.JWTUtil;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.CookieParam;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.NewCookie;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;

@Path("/auth")
public class AuthResource {
    @Inject
    Logger log;
    @Inject
    CognitoAuthService authService;

    @ConfigProperty(name = "cognito.domain")
    String cognitoDomain;

    @ConfigProperty(name = "cognito.client-id")
    String clientId;

    @ConfigProperty(name = "cognito.logout-uri")
    String logoutUri;

    @ConfigProperty(name = "cognito.landing-page-uri")
    String landingPageUri;

    @POST
    @Path("/callback")
    @Consumes(MediaType.APPLICATION_JSON)
    public Response callback(CallbackRequest request) {
        TokenResponse tokens = null;
        try {
            tokens = authService.exchangeCode(request.code(), request.codeVerifier());
        } catch (Exception e) {
            log.errorf("callback call failed. %s: %s", e.getClass().getSimpleName(), e.getMessage());
            throw new UnauthorizedException(e);
        }

        var refreshCookie = new NewCookie.Builder("refresh_token") //
                .value(tokens.refreshToken()) //
                .path("/api/auth") //
                .httpOnly(true) //
                .secure(true) //
                .sameSite(NewCookie.SameSite.STRICT) //
                .maxAge((int) Duration.ofDays(30).toSeconds()) //
                .build();
        return Response.ok(Map.of("access_token", tokens.accessToken(), "id_token", tokens.idToken())) //
                .cookie(refreshCookie).build();
    }

    @POST
    @Path("/refresh")
    @Produces(MediaType.APPLICATION_JSON)
    public Response refresh(@CookieParam("refresh_token") String refreshToken) {
        if (refreshToken == null) {
            return Response.status(Response.Status.UNAUTHORIZED).build();
        }
        try {
            var tokens = authService.refresh(refreshToken);
            return Response.ok(Map.of("access_token", tokens.accessToken(), "id_token", tokens.idToken())).build();
        } catch (Exception e) {
            log.errorf("refresh call failed. %s: %s", e.getClass().getSimpleName(), e.getMessage());
            return Response.status(Response.Status.UNAUTHORIZED).build();
        }
    }

    @GET
    @Path("/logout")
    public Response logout() {
        var expired = new NewCookie.Builder("refresh_token") //
                .value("") //
                .path("/api/auth") //
                .httpOnly(true) //
                .secure(true) //
                .sameSite(NewCookie.SameSite.STRICT) //
                .maxAge(0) //
                .build();

        String cognitoLogoutUrl = cognitoDomain + "/logout?client_id=" + clientId + "&logout_uri=" + URLEncoder.encode(logoutUri, StandardCharsets.UTF_8);

        return Response.seeOther(URI.create(cognitoLogoutUrl)).cookie(expired).build();
    }

    @GET
    @Path("/me")
    @Authenticated
    @Produces(MediaType.APPLICATION_JSON)
    public Response me(@Context SecurityIdentity identity) {
        var sub = JWTUtil.getSub(identity);
        if (sub == null) {
            return Response.ok().build();
        }
        return Response.ok(Map.of("sub", sub)).build();
    }
}