package it.vitalegi.pathfinder.ingestion.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Variabili di configurazione: file .env (se presente) e variabili d'ambiente. Come il formato .env comune,
 * una variabile d'ambiente già definita vince sul valore nel file.
 */
public final class EnvConfig {

    public static final List<String> REQUIRED_UPLOAD_KEYS = List.of( //
            "INGEST_API_URL", "INGEST_API_KEY", "SFTP_HOST", "SFTP_USERNAME", "SFTP_KEY_PATH", "SFTP_REMOTE_BASE_DIR");

    private final Map<String, String> values;

    public EnvConfig(Map<String, String> values) {
        this.values = Map.copyOf(values);
    }

    /**
     * @param envFile   file esplicito (deve esistere); se null si usa ".env" nella cartella corrente, se c'è
     * @param systemEnv variabili d'ambiente del processo
     */
    public static EnvConfig load(Path envFile, Map<String, String> systemEnv) throws IOException {
        Map<String, String> merged = new LinkedHashMap<>();
        Path file = envFile != null ? envFile : Path.of(".env");
        if (envFile != null || Files.isRegularFile(file)) {
            merged.putAll(parseDotEnv(Files.readAllLines(file, StandardCharsets.UTF_8)));
        }
        merged.putAll(systemEnv);
        return new EnvConfig(merged);
    }

    /** KEY=VALUE per riga; supporta commenti (#), "export ", valori tra virgolette singole o doppie. */
    public static Map<String, String> parseDotEnv(List<String> lines) {
        Map<String, String> result = new LinkedHashMap<>();
        for (String raw : lines) {
            String line = raw.strip();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            if (line.startsWith("export ")) {
                line = line.substring("export ".length()).strip();
            }
            int eq = line.indexOf('=');
            if (eq <= 0) {
                continue;
            }
            String key = line.substring(0, eq).strip();
            String value = line.substring(eq + 1).strip();
            if (value.length() >= 2 && (value.startsWith("\"") && value.endsWith("\"") || value.startsWith("'") && value.endsWith("'"))) {
                value = value.substring(1, value.length() - 1);
            } else {
                int comment = value.indexOf(" #");
                if (comment >= 0) {
                    value = value.substring(0, comment).strip();
                }
            }
            result.put(key, value);
        }
        return result;
    }

    public Optional<String> get(String key) {
        String v = values.get(key);
        return v == null || v.isBlank() ? Optional.empty() : Optional.of(v);
    }

    public List<String> missingUploadKeys() {
        List<String> missing = new ArrayList<>();
        for (String key : REQUIRED_UPLOAD_KEYS) {
            if (get(key).isEmpty()) {
                missing.add(key);
            }
        }
        return missing;
    }

    /** Configurazione di upload; da chiamare solo se {@link #missingUploadKeys()} è vuota. */
    public UploadConfig uploadConfig() {
        List<String> missing = missingUploadKeys();
        if (!missing.isEmpty()) {
            throw new IllegalStateException("Config mancante: " + String.join(", ", missing));
        }
        int port;
        try {
            port = Integer.parseInt(get("SFTP_PORT").orElse("22"));
        } catch (NumberFormatException e) {
            throw new IllegalStateException("SFTP_PORT non è un numero");
        }
        return new UploadConfig( //
                get("INGEST_API_URL").orElseThrow(), //
                get("INGEST_API_KEY").orElseThrow(), //
                get("SFTP_HOST").orElseThrow(), //
                port, //
                get("SFTP_USERNAME").orElseThrow(), //
                Path.of(get("SFTP_KEY_PATH").orElseThrow()), //
                get("SFTP_KEY_PASSPHRASE").orElse(null), //
                get("SFTP_REMOTE_BASE_DIR").orElseThrow(), //
                get("SFTP_KNOWN_HOSTS").map(Path::of).orElse(null));
    }
}
