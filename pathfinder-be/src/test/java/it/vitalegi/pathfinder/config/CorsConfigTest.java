package it.vitalegi.pathfinder.config;

import io.smallrye.config.EnvConfigSource;
import io.smallrye.config.PropertiesConfigSource;
import io.smallrye.config.SmallRyeConfig;
import io.smallrye.config.SmallRyeConfigBuilder;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** L'origine ammessa arriva dall'ambiente: nel jar non c'e' nessun dominio, nemmeno quello dello sviluppo. */
class CorsConfigTest {

    @Test
    void given_prodWithoutVariable_when_readOrigins_then_noneIsAllowed() throws IOException {
        // given
        SmallRyeConfig config = prodConfig(Map.of());

        // when / then
        assertThat(config.getOptionalValue("quarkus.http.cors.origins", String.class)).isEmpty();
    }

    @Test
    void given_prodWithStandardVariable_when_readOrigins_then_itsValue() throws IOException {
        // given
        SmallRyeConfig config = prodConfig(Map.of("QUARKUS_HTTP_CORS_ORIGINS", "https://app.example.test"));

        // when / then
        assertThat(config.getValue("quarkus.http.cors.origins", String.class)).isEqualTo("https://app.example.test");
    }

    private static SmallRyeConfig prodConfig(Map<String, String> environment) throws IOException {
        return new SmallRyeConfigBuilder().addDefaultInterceptors().withProfile("prod") //
                .withSources(new PropertiesConfigSource(CorsConfigTest.class.getResource("/application.properties"), 100)) //
                .withSources(new EnvConfigSource(environment, 300)).build();
    }
}
