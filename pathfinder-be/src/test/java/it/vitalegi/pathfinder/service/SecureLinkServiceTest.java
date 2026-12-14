package it.vitalegi.pathfinder.service;

import org.junit.jupiter.api.Test;

import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SecureLinkServiceTest {

    private static final Instant START = Instant.parse("2026-12-15T10:00:00Z");
    private static final String PATH = "/thumb/abc.jpg";

    private static SecureLinkService serviceAt(Instant now) {
        var service = new SecureLinkService();
        service.secureLinkSecret = "segreto";
        service.baseUrl = "https://media.example.test/media";
        service.clock = Clock.fixed(now, ZoneOffset.UTC);
        return service;
    }

    private static long expiresOf(String url) {
        var query = URI.create(url).getQuery();
        for (var param : query.split("&")) {
            if (param.startsWith("expires=")) {
                return Long.parseLong(param.substring("expires=".length()));
            }
        }
        throw new AssertionError("expires mancante in " + url);
    }

    /** Istanti, ora per ora, in cui l'URL del path cambia nei prossimi giorni. */
    private static List<Instant> changes(String path, int days) {
        var result = new ArrayList<Instant>();
        var previous = serviceAt(START).buildSecureLink(path);
        for (int h = 1; h <= days * 24; h++) {
            var now = START.plus(Duration.ofHours(h));
            var url = serviceAt(now).buildSecureLink(path);
            if (!url.equals(previous)) {
                result.add(now);
            }
            previous = url;
        }
        return result;
    }

    @Test
    void sign_matchesTheNginxSecureLinkFormula() {
        // md5 base64url senza padding di "<expires><uri> <secret>", calcolato a parte
        assertEquals("5xDofDpZ4UhXBUiddS4-GA", serviceAt(START).sign(PATH, 1767225600L));
    }

    @Test
    void buildSecureLink_pathWithoutLeadingSlash_isSignedWithIt() {
        var url = serviceAt(START).buildSecureLink("thumb/abc.jpg");

        assertTrue(url.startsWith("https://media.example.test/media/thumb/abc.jpg?md5="), url);
        assertEquals(serviceAt(START).buildSecureLink(PATH), url);
    }

    @Test
    void buildSecureLink_sameWindow_returnsTheSameUrl() {
        var changes = changes(PATH, 45);

        assertEquals(3, changes.size(), "45 giorni contengono 3 cambi di finestra da 15: " + changes);
        assertEquals(Duration.ofDays(15), Duration.between(changes.get(0), changes.get(1)));
        assertEquals(Duration.ofDays(15), Duration.between(changes.get(1), changes.get(2)));
    }

    @Test
    void buildSecureLink_anyTime_isValidForAtLeast15AndAtMost30Days() {
        for (int h = 0; h <= 40 * 24; h++) {
            var now = START.plus(Duration.ofHours(h));

            var remaining = Duration.ofSeconds(expiresOf(serviceAt(now).buildSecureLink(PATH)) - now.getEpochSecond());

            assertTrue(remaining.compareTo(Duration.ofDays(15)) > 0, now + ": " + remaining);
            assertTrue(remaining.compareTo(Duration.ofDays(30)) <= 0, now + ": " + remaining);
        }
    }

    @Test
    void buildSecureLink_differentPaths_changeAtDifferentTimes() {
        assertNotEquals(changes("/thumb/abc.jpg", 15), changes("/thumb/def.jpg", 15));
    }
}
