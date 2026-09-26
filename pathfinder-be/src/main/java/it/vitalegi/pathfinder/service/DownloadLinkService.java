package it.vitalegi.pathfinder.service;

import it.vitalegi.pathfinder.dto.SignedDownloadLinkDto;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@ApplicationScoped
public class DownloadLinkService {

    private static final String HMAC_ALGORITHM = "HmacSHA256";

    @ConfigProperty(name = "media.download.link.secret")
    String secret;

    @ConfigProperty(name = "media.download.link.ttl-seconds", defaultValue = "120")
    long ttlSeconds;

    public SignedDownloadLinkDto sign(List<UUID> mediaIds) {
        long expires = Instant.now().getEpochSecond() + ttlSeconds;
        String ids = joinIds(mediaIds);
        String signature = hmac(ids, expires);
        return new SignedDownloadLinkDto(ids, expires, signature);
    }

    public List<UUID> validate(String ids, long expires, String signature) {
        if (ids == null || ids.isBlank() || signature == null || signature.isBlank()) {
            throw new WebApplicationException("Missing params", Response.Status.BAD_REQUEST);
        }
        if (Instant.now().getEpochSecond() > expires) {
            throw new WebApplicationException("Expired link", Response.Status.GONE);
        }

        String expectedSignature = hmac(ids, expires);
        if (!constantTimeEquals(expectedSignature, signature)) {
            throw new WebApplicationException("Invalid signature", Response.Status.FORBIDDEN);
        }

        return parseIds(ids);
    }

    private String joinIds(List<UUID> mediaIds) {
        return mediaIds.stream().map(UUID::toString).collect(Collectors.joining(","));
    }

    private List<UUID> parseIds(String ids) {
        try {
            return Arrays.stream(ids.split(",")).map(UUID::fromString).toList();
        } catch (IllegalArgumentException e) {
            throw new WebApplicationException("malformed param", Response.Status.BAD_REQUEST);
        }
    }

    private String hmac(String ids, long expires) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC_ALGORITHM));
            byte[] raw = mac.doFinal((ids + "|" + expires).getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            throw new IllegalStateException("Failed evaluating HMAC", e);
        }
    }

    private boolean constantTimeEquals(String a, String b) {
        return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }
}
