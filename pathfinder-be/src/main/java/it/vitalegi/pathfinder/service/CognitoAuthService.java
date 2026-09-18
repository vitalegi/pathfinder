package it.vitalegi.pathfinder.service;

import it.vitalegi.pathfinder.client.CognitoOAuthClient;
import it.vitalegi.pathfinder.client.TokenResponse;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.core.MultivaluedHashMap;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.eclipse.microprofile.rest.client.inject.RestClient;

@ApplicationScoped
public class CognitoAuthService {

    @Inject
    @RestClient
    CognitoOAuthClient oauthClient;

    @ConfigProperty(name = "cognito.client-id")
    String clientId;

    @ConfigProperty(name = "cognito.redirect-uri")
    String redirectUri;

    public TokenResponse exchangeCode(String code, String codeVerifier) {
        var form = new MultivaluedHashMap<String, String>();
        form.add("grant_type", "authorization_code");
        form.add("client_id", clientId);
        form.add("code", code);
        form.add("redirect_uri", redirectUri);
        form.add("code_verifier", codeVerifier);
        return oauthClient.exchangeToken(form);
    }

    public TokenResponse refresh(String refreshToken) {
        var form = new MultivaluedHashMap<String, String>();
        form.add("grant_type", "refresh_token");
        form.add("client_id", clientId);
        form.add("refresh_token", refreshToken);
        return oauthClient.exchangeToken(form);
    }
}