package it.vitalegi.pathfinder.ingestion.cli;

import it.vitalegi.pathfinder.ingestion.cli.ArgsParser.Mode;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ArgsParserTest {

    @Test
    void parse_positionalOnly() throws Exception {
        Args args = ArgsParser.parse(new String[]{"C:\\Foto", "out"}, Mode.PREPARATION);
        assertEquals(Path.of("C:\\Foto"), args.sourceDir());
        assertEquals(Path.of("out"), args.outputDir());
        assertNull(args.file());
        assertNull(args.limit());
        assertFalse(args.retryFailed());
        assertFalse(args.noUpload());
    }

    @Test
    void parse_allOptions_inBothSyntaxes() throws Exception {
        Args args = ArgsParser.parse(new String[]{"--limit", "200", "src", "--file=a b/IMG 1.heic", "out", "--retry-failed", //
                "--no-upload", "--env-file", ".env.prod"}, Mode.PREPARATION);
        assertEquals(200, args.limit());
        assertEquals(Path.of("a b/IMG 1.heic"), args.file());
        assertTrue(args.retryFailed());
        assertTrue(args.noUpload());
        assertEquals(Path.of(".env.prod"), args.envFile());
    }

    @Test
    void parse_help() throws Exception {
        assertTrue(ArgsParser.parse(new String[]{"-h"}, Mode.INGESTION).help());
    }

    @Test
    void parse_wrongPositionalCount_fails() {
        var e = assertThrows(UsageException.class, () -> ArgsParser.parse(new String[]{"only-one"}, Mode.PREPARATION));
        assertTrue(e.getMessage().contains("2 argomenti"));
    }

    @Test
    void parse_missingValue_fails() {
        assertThrows(UsageException.class, () -> ArgsParser.parse(new String[]{"src", "out", "--limit"}, Mode.PREPARATION));
        assertThrows(UsageException.class, () -> ArgsParser.parse(new String[]{"src", "out", "--file", "--limit", "3"}, Mode.PREPARATION));
    }

    @Test
    void parse_invalidLimit_fails() {
        assertThrows(UsageException.class, () -> ArgsParser.parse(new String[]{"src", "out", "--limit", "abc"}, Mode.PREPARATION));
        assertThrows(UsageException.class, () -> ArgsParser.parse(new String[]{"src", "out", "--limit=0"}, Mode.PREPARATION));
    }

    @Test
    void parse_unknownOrPreparationOnlyOption_fails() {
        assertThrows(UsageException.class, () -> ArgsParser.parse(new String[]{"src", "out", "--verbose"}, Mode.PREPARATION));
        assertThrows(UsageException.class, () -> ArgsParser.parse(new String[]{"src", "out", "--retry-failed"}, Mode.INGESTION));
        assertThrows(UsageException.class, () -> ArgsParser.parse(new String[]{"src", "out", "--no-upload"}, Mode.INGESTION));
        assertThrows(UsageException.class, () -> ArgsParser.parse(new String[]{"src", "out", "--prune-uploaded-assets"}, Mode.PREPARATION));
    }

    @Test
    void parse_pruneUploadedAssets_onlyForIngestion() throws Exception {
        assertTrue(ArgsParser.parse(new String[]{"src", "out", "--prune-uploaded-assets"}, Mode.INGESTION).pruneUploadedAssets());
        assertFalse(ArgsParser.parse(new String[]{"src", "out"}, Mode.INGESTION).pruneUploadedAssets());
        assertTrue(ArgsParser.usage(Mode.INGESTION).contains("--prune-uploaded-assets"));
        assertFalse(ArgsParser.usage(Mode.PREPARATION).contains("--prune-uploaded-assets"));
    }

    @Test
    void usage_listsModeSpecificOptions() {
        assertTrue(ArgsParser.usage(Mode.PREPARATION).contains("--retry-failed"));
        assertFalse(ArgsParser.usage(Mode.INGESTION).contains("--retry-failed"));
    }
}
