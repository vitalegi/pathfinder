package it.vitalegi.pathfinder.config;

import io.smallrye.config.PropertiesConfigSource;
import io.smallrye.config.SmallRyeConfig;
import io.smallrye.config.SmallRyeConfigBuilder;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.Map;
import java.util.NoSuchElementException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** In produzione la chiave di ingestion non ha un valore predefinito: senza, l'applicazione non parte. */
class IngestApiKeyConfigTest {

    private static final String KEY = "ingest.api.key";

    @Test
    void given_prodWithoutKey_when_readKey_then_fails() throws IOException {
        // given
        SmallRyeConfig config = prodConfig(Map.of());

        // when / then
        assertThatThrownBy(() -> config.getValue(KEY, String.class)).isInstanceOf(NoSuchElementException.class);
    }

    @Test
    void given_prodWithEmptyKey_when_readKey_then_fails() throws IOException {
        // given: cosi' arriva da docker compose una variabile che manca nel .env
        SmallRyeConfig config = prodConfig(Map.of("INGEST_API_KEY", ""));

        // when / then
        assertThatThrownBy(() -> config.getValue(KEY, String.class)).isInstanceOf(NoSuchElementException.class);
    }

    @Test
    void given_prodWithKey_when_readKey_then_valueOfTheVariable() throws IOException {
        // given
        SmallRyeConfig config = prodConfig(Map.of("INGEST_API_KEY", "secret"));

        // when
        String key = config.getValue(KEY, String.class);

        // then
        assertThat(key).isEqualTo("secret");
    }

    private static SmallRyeConfig prodConfig(Map<String, String> environment) throws IOException {
        return new SmallRyeConfigBuilder().addDefaultInterceptors().withProfile("prod") //
                .withSources(new PropertiesConfigSource(IngestApiKeyConfigTest.class.getResource("/application.properties"), 100)) //
                .withSources(new PropertiesConfigSource(environment, "env", 300)).build();
    }
}
