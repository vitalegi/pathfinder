package it.vitalegi.pathfinder.config;

import com.sun.net.httpserver.HttpServer;
import io.quarkus.test.common.QuarkusTestResourceLifecycleManager;
import io.smallrye.jwt.build.Jwt;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigInteger;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPublicKey;
import java.util.Arrays;
import java.util.Base64;
import java.util.Map;

/**
 * Servizio {@code auth} finto, che serve le chiavi pubbliche del pool. L'issuer non esiste: se il backend provasse a
 * contattarlo i token non sarebbero validati. Il server si accende e si spegne dai test ({@link #up}, {@link #down}).
 */
public class AuthKeysResource implements QuarkusTestResourceLifecycleManager {

    static final String ISSUER = "https://issuer.invalid/pool";
    private static final String PATH = "/internal/jwks/pathfinder";
    private static final KeyPair KEYS = newKeys();

    private static HttpServer server;
    private static int port;

    @Override
    public Map<String, String> start() {
        try (ServerSocket socket = new ServerSocket(0)) {
            port = socket.getLocalPort();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return Map.of(
                "quarkus.oidc.tenant-enabled", "true",
                "quarkus.oidc.auth-server-url", ISSUER,
                "quarkus.oidc.jwks-path", "http://localhost:" + port + PATH);
    }

    @Override
    public void stop() {
        down();
    }

    static void up() {
        try {
            server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 0);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        server.createContext(PATH, exchange -> {
            byte[] body = jwks().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
    }

    static void down() {
        if (server != null) {
            server.stop(0);
            server = null;
        }
    }

    /** Access token come quelli di Cognito, firmato con la chiave servita da questo server. */
    static String token(String issuer, String clientId, String tokenUse) {
        return sign(KEYS, issuer, clientId, tokenUse);
    }

    /** Come {@link #token}, ma firmato con un'altra chiave che si dichiara la stessa. */
    static String forgedToken(String clientId) {
        return sign(newKeys(), ISSUER, clientId, "access");
    }

    private static String sign(KeyPair keys, String issuer, String clientId, String tokenUse) {
        return Jwt.issuer(issuer).subject("user-1").claim("client_id", clientId).claim("token_use", tokenUse)
                .expiresIn(300).jws().keyId("k1").sign(keys.getPrivate());
    }

    private static String jwks() {
        RSAPublicKey key = (RSAPublicKey) KEYS.getPublic();
        return """
                {"keys":[{"kty":"RSA","kid":"k1","alg":"RS256","use":"sig","n":"%s","e":"%s"}]}
                """.formatted(base64Url(key.getModulus()), base64Url(key.getPublicExponent()));
    }

    private static String base64Url(BigInteger value) {
        byte[] bytes = value.toByteArray();
        if (bytes[0] == 0) {
            bytes = Arrays.copyOfRange(bytes, 1, bytes.length);
        }
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static KeyPair newKeys() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
