package it.vitalegi.pathfinder.config;

import io.quarkus.test.junit.QuarkusTest;
import org.eclipse.microprofile.config.Config;
import org.eclipse.microprofile.config.ConfigProvider;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Il token di un'altra app dello stesso pool deve essere rifiutato: il controllo e' sul claim client_id. */
@QuarkusTest
class OidcConfigTest {

    private final Config config = ConfigProvider.getConfig();

    @Test
    void given_oidcClientId_when_readRequiredClaims_then_clientIdClaimIsDerivedFromIt() {
        // given
        String clientId = config.getValue("quarkus.oidc.client-id", String.class);

        // when
        String required = config.getValue("quarkus.oidc.token.required-claims.client_id", String.class);

        // then
        assertThat(clientId).isNotBlank();
        assertThat(required).isEqualTo(clientId);
    }

    @Test
    void given_serviceApplication_when_readRequiredClaims_then_onlyAccessTokensAreAccepted() {
        // given / when
        String tokenUse = config.getValue("quarkus.oidc.token.required-claims.token_use", String.class);
        String type = config.getValue("quarkus.oidc.application-type", String.class);

        // then
        assertThat(type).isEqualTo("service");
        assertThat(tokenUse).isEqualTo("access");
    }
}
