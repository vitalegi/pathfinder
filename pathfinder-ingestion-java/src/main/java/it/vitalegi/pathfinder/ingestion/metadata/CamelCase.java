package it.vitalegi.pathfinder.ingestion.metadata;

import java.util.Locale;
import java.util.regex.Pattern;

/** Nomi dei tag EXIF in camelCase, identici a quelli dei media già caricati (vecchi script Python). */
public final class CamelCase {

    /** Sigla maiuscola iniziale seguita da una parola, da una cifra o dalla fine: "MIMEType" → "mime"+"Type". */
    private static final Pattern LEADING_ACRONYM = Pattern.compile("^([A-Z]+)(?=[A-Z][a-z]|\\d|$)");

    private CamelCase() {
    }

    public static String toStrictCamelCase(String s) {
        if (s == null || s.isEmpty()) {
            return s;
        }
        var m = LEADING_ACRONYM.matcher(s);
        String result = m.find() ? m.group(1).toLowerCase(Locale.ROOT) + s.substring(m.end()) : s;
        return result.substring(0, 1).toLowerCase(Locale.ROOT) + result.substring(1);
    }
}
