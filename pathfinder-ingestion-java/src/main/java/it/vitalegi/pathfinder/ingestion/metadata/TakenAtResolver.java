package it.vitalegi.pathfinder.ingestion.metadata;

import com.fasterxml.jackson.databind.JsonNode;

import java.time.DateTimeException;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.List;
import java.util.regex.Pattern;

/** Data di scatto: EXIF DateTimeOriginal, poi CreateDate, poi data nel nome del file. */
public final class TakenAtResolver {

    private static final DateTimeFormatter EXIF_FORMAT = DateTimeFormatter.ofPattern("uuuu:MM:dd HH:mm:ss").withResolverStyle(ResolverStyle.STRICT);
    /** Stesso formato dei media già caricati (datetime.isoformat() dei vecchi script Python): "2025-07-12T18:42:00+02:00". */
    static final DateTimeFormatter OUTPUT_FORMAT = DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ssxxx");

    private record FilenamePattern(String name, Pattern pattern, boolean hasTime) {
    }

    /** Fallback dal nome del file, provati in ordine (es. 20220812_123832659_iOS.heic). */
    private static final List<FilenamePattern> FILENAME_PATTERNS = List.of( //
            new FilenamePattern("iOS_export", Pattern.compile("^(?<y>\\d{4})(?<mo>\\d{2})(?<d>\\d{2})_(?<h>\\d{2})(?<mi>\\d{2})(?<s>\\d{2})(?<ms>\\d{3})_iOS"), true), //
            new FilenamePattern("generic_datetime", Pattern.compile("(?<y>20\\d{2})(?<mo>\\d{2})(?<d>\\d{2})[_-]?(?<h>\\d{2})(?<mi>\\d{2})(?<s>\\d{2})"), true), //
            new FilenamePattern("generic_date_only", Pattern.compile("(?<y>20\\d{2})[_-]?(?<mo>\\d{2})[_-]?(?<d>\\d{2})"), false));

    private TakenAtResolver() {
    }

    public static TakenAt resolve(JsonNode exif, String filename) {
        String takenAt = parseExifDateTime(text(exif, "DateTimeOriginal"), text(exif, "OffsetTimeOriginal"));
        if (takenAt == null) {
            takenAt = parseExifDateTime(text(exif, "CreateDate"), text(exif, "OffsetTime"));
        }
        if (takenAt != null) {
            return new TakenAt(takenAt, "exif");
        }
        takenAt = parseDateFromFilename(filename);
        return takenAt != null ? new TakenAt(takenAt, "filename") : null;
    }

    /** "2025:07:12 18:42:00" + "+02:00"; senza offset (o con offset non valido) si assume UTC. */
    public static String parseExifDateTime(String date, String offset) {
        if (date == null || date.isBlank()) {
            return null;
        }
        LocalDateTime local;
        try {
            local = LocalDateTime.parse(date.strip(), EXIF_FORMAT);
        } catch (DateTimeParseException e) {
            return null;
        }
        return OUTPUT_FORMAT.format(OffsetDateTime.of(local, parseOffset(offset)));
    }

    static ZoneOffset parseOffset(String offset) {
        if (offset == null || offset.isBlank()) {
            return ZoneOffset.UTC;
        }
        try {
            String o = offset.strip();
            int sign = o.startsWith("-") ? -1 : 1;
            String[] parts = o.replaceFirst("^[+-]", "").split(":");
            return ZoneOffset.ofHoursMinutes(sign * Integer.parseInt(parts[0]), sign * Integer.parseInt(parts[1]));
        } catch (RuntimeException e) {
            return ZoneOffset.UTC;
        }
    }

    public static String parseDateFromFilename(String filename) {
        for (FilenamePattern fp : FILENAME_PATTERNS) {
            var m = fp.pattern().matcher(filename);
            if (!m.find()) {
                continue;
            }
            try {
                var dt = LocalDateTime.of( //
                        Integer.parseInt(m.group("y")), Integer.parseInt(m.group("mo")), Integer.parseInt(m.group("d")), //
                        fp.hasTime() ? Integer.parseInt(m.group("h")) : 0, //
                        fp.hasTime() ? Integer.parseInt(m.group("mi")) : 0, //
                        fp.hasTime() ? Integer.parseInt(m.group("s")) : 0);
                return OUTPUT_FORMAT.format(dt.atOffset(ZoneOffset.UTC));
            } catch (DateTimeException e) {
                // data impossibile (es. mese 13): prova il pattern successivo
            }
        }
        return null;
    }

    private static String text(JsonNode node, String field) {
        JsonNode v = node == null ? null : node.get(field);
        return v == null || v.isNull() ? null : v.asText();
    }
}
