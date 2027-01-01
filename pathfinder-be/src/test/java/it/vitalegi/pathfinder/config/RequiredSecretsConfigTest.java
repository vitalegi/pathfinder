package it.vitalegi.pathfinder.config;

import io.smallrye.config.EnvConfigSource;
import io.smallrye.config.PropertiesConfigSource;
import io.smallrye.config.SmallRyeConfig;
import io.smallrye.config.SmallRyeConfigBuilder;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.util.Map;
import java.util.NoSuchElementException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** In produzione i segreti e i percorsi dei media non hanno un valore predefinito: se ne manca uno, l'applicazione non parte. */
class RequiredSecretsConfigTest {

    @ParameterizedTest
    @CsvSource({"ingest.api.key, INGEST_API_KEY", "media.secure.link.secret, MEDIA_SECURE_LINK_SECRET", //
            "media.download.link.secret, MEDIA_DOWNLOAD_LINK_SECRET", //
            "media.secure.link.baseUrl, MEDIA_SECURE_LINK_BASEURL", "media.local.dir, MEDIA_LOCAL_DIR"})
    void given_prodWithoutVariable_when_readSecret_then_fails(String property, String variable) throws IOException {
        // given
        SmallRyeConfig config = prodConfig(Map.of());

        // when / then
        assertThatThrownBy(() -> config.getValue(property, String.class)).isInstanceOf(NoSuchElementException.class);
    }

    @ParameterizedTest
    @CsvSource({"ingest.api.key, INGEST_API_KEY", "media.secure.link.secret, MEDIA_SECURE_LINK_SECRET", //
            "media.download.link.secret, MEDIA_DOWNLOAD_LINK_SECRET", //
            "media.secure.link.baseUrl, MEDIA_SECURE_LINK_BASEURL", "media.local.dir, MEDIA_LOCAL_DIR"})
    void given_prodWithEmptyVariable_when_readSecret_then_fails(String property, String variable) throws IOException {
        // given: cosi' arriva da docker compose una variabile che manca nel .env
        SmallRyeConfig config = prodConfig(Map.of(variable, ""));

        // when / then
        assertThatThrownBy(() -> config.getValue(property, String.class)).isInstanceOf(NoSuchElementException.class);
    }

    @ParameterizedTest
    @CsvSource({"ingest.api.key, INGEST_API_KEY", "media.secure.link.secret, MEDIA_SECURE_LINK_SECRET", //
            "media.download.link.secret, MEDIA_DOWNLOAD_LINK_SECRET", //
            "media.secure.link.baseUrl, MEDIA_SECURE_LINK_BASEURL", "media.local.dir, MEDIA_LOCAL_DIR"})
    void given_prodWithVariable_when_readSecret_then_itsValue(String property, String variable) throws IOException {
        // given
        SmallRyeConfig config = prodConfig(Map.of(variable, "secret"));

        // when
        String secret = config.getValue(property, String.class);

        // then
        assertThat(secret).isEqualTo("secret");
    }

    private static SmallRyeConfig prodConfig(Map<String, String> environment) throws IOException {
        return new SmallRyeConfigBuilder().addDefaultInterceptors().withProfile("prod") //
                .withSources(new PropertiesConfigSource(RequiredSecretsConfigTest.class.getResource("/application.properties"), 100)) //
                .withSources(new EnvConfigSource(environment, 300)).build();
    }
}
