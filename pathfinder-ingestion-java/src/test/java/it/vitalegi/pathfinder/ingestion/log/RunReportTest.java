package it.vitalegi.pathfinder.ingestion.log;

import it.vitalegi.pathfinder.ingestion.ingest.IngestionService;
import it.vitalegi.pathfinder.ingestion.prep.PreparationService;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RunReportTest {

    @Test
    void duration_isShortAndReadable() {
        assertEquals("0,4 s", RunReport.duration(Duration.ofMillis(400).toNanos()));
        assertEquals("12,3 s", RunReport.duration(Duration.ofMillis(12_340).toNanos()));
        assertEquals("3m 05s", RunReport.duration(Duration.ofSeconds(185).toNanos()));
        assertEquals("2h 01m 09s", RunReport.duration(Duration.ofSeconds(7269).toNanos()));
    }

    @Test
    void preparation_reportsCountsTimesAndAverages() {
        var s = new PreparationService.Summary();
        s.found = 100;
        s.skipped = 90;
        s.worked = 10;
        s.prepared = 6;
        s.reused = 1;
        s.incomplete = 1;
        s.failed = 2;
        s.uploaded = 6;
        s.uploadFailed = 1;
        s.prepareNanos = Duration.ofSeconds(50).toNanos();
        s.uploadNanos = Duration.ofSeconds(14).toNanos();

        var lines = RunReport.preparation(s, Duration.ofSeconds(65).toNanos());

        assertEquals(List.of( //
                "Riepilogo", //
                "  File: 100 trovati, 90 già aggiornati, 10 elaborati", //
                "  Preparazione: 10 file in 50,0 s (media 5,0 s): ok 7 (di cui 1 riusati), incompleti 1, ko 2", //
                "  Invio: 7 media in 14,0 s (media 2,0 s): ok 6, ko 1", //
                "  Durata totale: 1m 05s"), lines);
    }

    @Test
    void preparation_withoutUploads_saysSo() {
        var s = new PreparationService.Summary();
        s.found = 1;
        s.worked = 1;
        s.prepared = 1;

        var lines = RunReport.preparation(s, 0);

        assertEquals("  Invio: nessuno", lines.get(3));
    }

    @Test
    void ingestion_reportsUploadsAndTime() {
        var s = new IngestionService.Summary(3, 1, 2, Duration.ofSeconds(8).toNanos());

        var lines = RunReport.ingestion(s, Duration.ofSeconds(9).toNanos());

        assertEquals(List.of( //
                "Riepilogo", //
                "  Invio: 4 media in 8,0 s (media 2,0 s): ok 3, ko 1, in attesa di correzione 2", //
                "  Durata totale: 9,0 s"), lines);
    }
}
