package it.vitalegi.pathfinder.config;

import io.quarkus.test.common.QuarkusTestResourceLifecycleManager;
import io.vertx.core.Vertx;
import io.vertx.core.http.HttpServer;
import io.vertx.core.http.HttpServerOptions;
import io.vertx.core.net.PfxOptions;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Server HTTPS locale che fa da provider OIDC finto (risponde solo al path delle chiavi). Il certificato e'
 * autofirmato e fidato dal client; {@link #san()} decide per quali nomi e' valido, cosi' i test possono provare che
 * il nome dell'host viene verificato.
 */
public abstract class TlsServerResource implements QuarkusTestResourceLifecycleManager {

    static final AtomicInteger REQUESTS = new AtomicInteger();
    private static final String PASSWORD = "changeit";

    private Vertx vertx;
    private Path dir;

    /** Subject alternative name del certificato, nel formato di keytool (es. `dns:localhost`). */
    protected abstract String san();

    @Override
    public Map<String, String> start() {
        REQUESTS.set(0);
        try {
            dir = Files.createTempDirectory("tls-test");
            Path keystore = dir.resolve("server.p12");
            Process keytool = new ProcessBuilder("keytool", "-genkeypair", "-alias", "server", "-keyalg", "RSA",
                    "-keysize", "2048", "-dname", "CN=pathfinder-test", "-ext", "san=" + san(), "-validity", "2",
                    "-storetype", "PKCS12", "-keystore", keystore.toString(), "-storepass", PASSWORD)
                    .redirectErrorStream(true).start();
            keytool.getInputStream().readAllBytes();
            if (keytool.waitFor() != 0) {
                throw new IllegalStateException("keytool failed");
            }
            vertx = Vertx.vertx();
            HttpServer server = vertx.createHttpServer(new HttpServerOptions().setSsl(true)
                            .setKeyCertOptions(new PfxOptions().setPath(keystore.toString()).setPassword(PASSWORD)))
                    .requestHandler(request -> {
                        REQUESTS.incrementAndGet();
                        request.response().setStatusCode(404).end();
                    })
                    .listen(0, "127.0.0.1").toCompletionStage().toCompletableFuture().get(10, TimeUnit.SECONDS);
            return Map.of(
                    "quarkus.oidc.tenant-enabled", "true",
                    "quarkus.oidc.auth-server-url", "https://localhost:" + server.actualPort() + "/pool",
                    "quarkus.oidc.discovery-enabled", "false",
                    "quarkus.oidc.jwks-path", "/jwks",
                    "quarkus.oidc.token.issuer", "any",
                    "quarkus.oidc.tls.tls-configuration-name", "fake-idp",
                    "quarkus.tls.fake-idp.trust-store.p12.path", keystore.toString(),
                    "quarkus.tls.fake-idp.trust-store.p12.password", PASSWORD);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    public void stop() {
        if (vertx != null) {
            vertx.close();
        }
    }
}
