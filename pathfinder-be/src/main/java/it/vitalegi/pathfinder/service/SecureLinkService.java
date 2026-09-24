package it.vitalegi.pathfinder.service;

import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;

@ApplicationScoped
public class SecureLinkService {

    @ConfigProperty(name = "media.secure.link.secret")
    String secureLinkSecret;
    @ConfigProperty(name = "media.secure.link.baseUrl", defaultValue = "http://localhost:80/media")
    String baseUrl;

    public String buildSecureLink(String path, Duration validity) {
        if (!path.startsWith("/")) {
            path = "/" + path;
        }
        long expires = Instant.now().plus(validity).getEpochSecond();
        String toHash = expires + path + " " + secureLinkSecret;
        byte[] digest = md5(toHash);
        String md5 = Base64.getEncoder().withoutPadding().encodeToString(digest).replace('+', '-').replace('/', '_');

        return baseUrl + path + "?md5=" + md5 + "&expires=" + expires;
    }

    protected byte[] md5(String toHash) {
        try {
            return MessageDigest.getInstance("MD5").digest(toHash.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException(e);
        }
    }
}
