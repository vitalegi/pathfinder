package it.vitalegi.pathfinder.ingestion.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EnvConfigTest {

    @Test
    void parseDotEnv_handlesCommentsQuotesAndExport() {
        var values = EnvConfig.parseDotEnv(List.of( //
                "# commento", //
                "", //
                "INGEST_API_URL=https://example.com/internal/ingest", //
                "export SFTP_HOST = raspberrypi.local ", //
                "SFTP_KEY_PATH=\"C:/Users/me/.ssh/key with spaces\"", //
                "SFTP_KEY_PASSPHRASE='a#b'", //
                "SFTP_PORT=2222 # porta non standard", //
                "INVALID LINE"));
        assertEquals("https://example.com/internal/ingest", values.get("INGEST_API_URL"));
        assertEquals("raspberrypi.local", values.get("SFTP_HOST"));
        assertEquals("C:/Users/me/.ssh/key with spaces", values.get("SFTP_KEY_PATH"));
        assertEquals("a#b", values.get("SFTP_KEY_PASSPHRASE"));
        assertEquals("2222", values.get("SFTP_PORT"));
        assertEquals(5, values.size());
    }

    @Test
    void load_environmentVariablesWinOverFile(@TempDir Path dir) throws Exception {
        Path env = dir.resolve(".env.dev");
        Files.writeString(env, "SFTP_HOST=from-file\nSFTP_USERNAME=pi\n");
        var config = EnvConfig.load(env, Map.of("SFTP_HOST", "from-env"));
        assertEquals("from-env", config.get("SFTP_HOST").orElseThrow());
        assertEquals("pi", config.get("SFTP_USERNAME").orElseThrow());
    }

    @Test
    void load_missingExplicitFile_fails(@TempDir Path dir) {
        assertThrows(Exception.class, () -> EnvConfig.load(dir.resolve("missing.env"), Map.of()));
    }

    @Test
    void uploadConfig_reportsMissingKeysAndDefaults() {
        var partial = new EnvConfig(Map.of("INGEST_API_URL", "u", "SFTP_HOST", " "));
        assertEquals(List.of("INGEST_API_KEY", "SFTP_HOST", "SFTP_USERNAME", "SFTP_KEY_PATH", "SFTP_REMOTE_BASE_DIR"), partial.missingUploadKeys());
        assertThrows(IllegalStateException.class, partial::uploadConfig);

        var full = new EnvConfig(Map.of("INGEST_API_URL", "u", "INGEST_API_KEY", "secret", "SFTP_HOST", "h", //
                "SFTP_USERNAME", "pi", "SFTP_KEY_PATH", "/k", "SFTP_REMOTE_BASE_DIR", "/media"));
        assertTrue(full.missingUploadKeys().isEmpty());
        var upload = full.uploadConfig();
        assertEquals(22, upload.sftpPort());
        assertNull(upload.sftpKeyPassphrase());
        assertNull(upload.knownHosts());
        assertFalse(upload.toString().contains("secret"), "il toString non deve esporre la chiave API");
    }
}
