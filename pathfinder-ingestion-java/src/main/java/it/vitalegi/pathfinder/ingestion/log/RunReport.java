package it.vitalegi.pathfinder.ingestion.log;

import it.vitalegi.pathfinder.ingestion.ingest.IngestionService;
import it.vitalegi.pathfinder.ingestion.prep.PreparationService;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Riepilogo di fine esecuzione: quanti file, quanto tempo per preparazione e invii, quanti ok e ko. */
public final class RunReport {

    private static final Locale IT = Locale.ITALY;

    private RunReport() {
    }

    public static List<String> preparation(PreparationService.Summary s, long totalNanos) {
        List<String> lines = new ArrayList<>();
        lines.add("Riepilogo");
        lines.add(String.format(IT, "  File: %d trovati, %d già aggiornati, %d elaborati", s.found, s.skipped, s.worked));
        lines.add(String.format(IT, "  Preparazione: %d file in %s%s: ok %d (di cui %d riusati), incompleti %d, ko %d", //
                s.worked, duration(s.prepareNanos), average(s.prepareNanos, s.worked), s.prepared + s.reused, s.reused, s.incomplete, s.failed));
        lines.add(uploads(s.uploaded, s.uploadFailed, s.uploadNanos, ""));
        lines.add("  Durata totale: " + duration(totalNanos));
        return lines;
    }

    public static List<String> ingestion(IngestionService.Summary s, long totalNanos) {
        return List.of("Riepilogo", //
                uploads(s.uploaded(), s.failed(), s.uploadNanos(), s.notReady() > 0 ? ", in attesa di correzione " + s.notReady() : ""), //
                "  Durata totale: " + duration(totalNanos));
    }

    private static String uploads(int ok, int ko, long nanos, String extra) {
        int count = ok + ko;
        if (count == 0) {
            return "  Invio: nessuno" + extra;
        }
        return String.format(IT, "  Invio: %d media in %s%s: ok %d, ko %d%s", count, duration(nanos), average(nanos, count), ok, ko, extra);
    }

    private static String average(long nanos, int count) {
        return count == 0 ? "" : " (media " + duration(nanos / count) + ")";
    }

    /** "0,4 s", "12,3 s", "3m 05s", "2h 01m 09s". */
    public static String duration(long nanos) {
        double seconds = nanos / 1e9;
        if (seconds < 60) {
            return String.format(IT, "%.1f s", seconds);
        }
        long total = Math.round(seconds);
        long h = total / 3600;
        long m = (total % 3600) / 60;
        long sec = total % 60;
        return h > 0 ? String.format(IT, "%dh %02dm %02ds", h, m, sec) : String.format(IT, "%dm %02ds", m, sec);
    }
}
