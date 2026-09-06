package it.vitalegi.pathfinder.util;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

public final class CursorCodec {

    private CursorCodec() {
    }

    public record Cursor(String sortDir, Instant takenAt, UUID mediaId) {
    }

    public static String encode(String sortDir, Instant takenAt, UUID mediaId) {
        String raw = sortDir + "|" + takenAt + "|" + mediaId;
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }

    public static Cursor decode(String cursor) {
        try {
            String raw = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8);
            String[] parts = raw.split("\\|", 3);
            if (parts.length != 3) {
                throw new IllegalArgumentException("Invalid cursor format");
            }
            return new Cursor(parts[0], Instant.parse(parts[1]), UUID.fromString(parts[2]));
        } catch (BadCursorException e) {
            throw e;
        } catch (Exception e) {
            throw new BadCursorException("Invalid cursor format", e);
        }
    }
}