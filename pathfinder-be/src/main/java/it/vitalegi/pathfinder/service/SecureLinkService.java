package it.vitalegi.pathfinder.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.util.Base64;

/**
 * URL firmati per nginx {@code secure_link}. La scadenza non dipende dall'istante esatto della richiesta ma dalla
 * finestra di {@link #STABLE_FOR} in cui cade: per tutta la finestra lo stesso path ha lo stesso URL, quindi browser e
 * CDN lo tengono in cache. Ogni link scade {@link #VALIDITY} dopo l'inizio della sua finestra, cioè resta valido
 * almeno {@code STABLE_FOR} dopo l'ultima volta che il backend lo restituisce.
 * <p>
 * Le finestre sono sfasate per path ({@code hashCode}, uguale su ogni JVM), così gli URL non cambiano tutti nello
 * stesso istante.
 */
@ApplicationScoped
public class SecureLinkService {

    public static final Duration STABLE_FOR = Duration.ofDays(15);
    public static final Duration VALIDITY = STABLE_FOR.multipliedBy(2);

    @ConfigProperty(name = "media.secure.link.secret")
    String secureLinkSecret;
    @ConfigProperty(name = "media.secure.link.baseUrl", defaultValue = "http://localhost:80/media")
    String baseUrl;
    @Inject
    Clock clock;

    public String buildSecureLink(String path) {
        if (!path.startsWith("/")) {
            path = "/" + path;
        }
        long expires = expiresAt(path);
        return baseUrl + path + "?md5=" + sign(path, expires) + "&expires=" + expires;
    }

    /** Inizio della finestra corrente del path (arrotondamento per difetto, sfasato per path) + {@link #VALIDITY}. */
    long expiresAt(String path) {
        long period = STABLE_FOR.toSeconds();
        long offset = Math.floorMod(path.hashCode(), period);
        long now = clock.instant().getEpochSecond();
        long windowStart = Math.floorDiv(now - offset, period) * period + offset;
        return windowStart + VALIDITY.toSeconds();
    }

    /** Firma attesa da {@code secure_link_md5 "$secure_link_expires$uri <secret>"}: md5 in base64url senza padding. */
    String sign(String path, long expires) {
        byte[] digest = md5(expires + path + " " + secureLinkSecret);
        return Base64.getEncoder().withoutPadding().encodeToString(digest).replace('+', '-').replace('/', '_');
    }

    protected byte[] md5(String toHash) {
        try {
            return MessageDigest.getInstance("MD5").digest(toHash.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException(e);
        }
    }
}
