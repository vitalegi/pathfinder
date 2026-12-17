package it.vitalegi.pathfinder.ingestion;

import it.vitalegi.pathfinder.ingestion.cli.Args;
import it.vitalegi.pathfinder.ingestion.cli.ArgsParser;
import it.vitalegi.pathfinder.ingestion.cli.UsageException;
import it.vitalegi.pathfinder.ingestion.config.EnvConfig;
import it.vitalegi.pathfinder.ingestion.ingest.BackgroundUploads;
import it.vitalegi.pathfinder.ingestion.ingest.IngestionService;
import it.vitalegi.pathfinder.ingestion.ingest.Uploads;
import it.vitalegi.pathfinder.ingestion.log.RunReport;
import it.vitalegi.pathfinder.ingestion.media.ExternalMediaTools;
import it.vitalegi.pathfinder.ingestion.prep.Hasher;
import it.vitalegi.pathfinder.ingestion.prep.PreparationService;
import it.vitalegi.pathfinder.ingestion.prep.Preparer;
import it.vitalegi.pathfinder.ingestion.prep.SourceFile;
import it.vitalegi.pathfinder.ingestion.prep.SourceScanner;
import it.vitalegi.pathfinder.ingestion.process.SystemProcessRunner;

import java.util.List;

/**
 * Genera miniature, preview e manifest per ogni foto/video della cartella sorgente. Ogni file preparato
 * correttamente viene caricato subito, se la configurazione di upload è presente (vedi .env).
 */
public final class PreparationMain {

    private PreparationMain() {
    }

    public static void main(String[] argv) {
        System.exit(run(argv));
    }

    static int run(String[] argv) {
        Args args;
        try {
            args = ArgsParser.parse(argv, ArgsParser.Mode.PREPARATION);
        } catch (UsageException e) {
            System.err.println(e.getMessage() + "\n\n" + ArgsParser.usage(ArgsParser.Mode.PREPARATION));
            return 2;
        }
        if (args.help()) {
            System.out.println(ArgsParser.usage(ArgsParser.Mode.PREPARATION));
            return 0;
        }
        try (PipelineContext rt = new PipelineContext(args.sourceDir(), args.outputDir(), Pipeline.PREPARATION_LOG)) {
            EnvConfig env = EnvConfig.load(args.envFile(), System.getenv());
            IngestionService ingestion = null;
            if (args.noUpload()) {
                rt.log.info("Upload disattivato (--no-upload): i file preparati si caricano con IngestionMain.");
            } else if (!env.missingUploadKeys().isEmpty()) {
                rt.log.info("Upload disattivato, config mancante: " + String.join(", ", env.missingUploadKeys()) //
                        + ". I file preparati si caricano poi con IngestionMain.");
            } else {
                ingestion = rt.ingestion(env.uploadConfig());
            }

            List<SourceFile> files = args.file() != null //
                    ? List.of(SourceScanner.single(rt.sourceDir, args.file())) //
                    : SourceScanner.scan(rt.sourceDir);
            rt.log.info("File trovati: " + files.size() + " (pipeline v" + Pipeline.VERSION + ")");

            var preparer = new Preparer(new ExternalMediaTools(new SystemProcessRunner(30)), rt.outputDir);
            // gli invii partono in un thread separato, prima l'arretrato già pronto: la preparazione non li aspetta
            Uploads uploads = ingestion == null ? null //
                    : new BackgroundUploads(ingestion, ingestion.pendingSha256(), BackgroundUploads.DEFAULT_CAPACITY, rt.ticker, rt.log);
            var service = new PreparationService(rt.sourceDir, rt.outputDir, rt.state, rt.cleanup, preparer, Hasher.SHA256, rt.log, rt.clock, rt.ticker, rt.locks, uploads);
            var summary = service.run(files, args.limit(), args.retryFailed());

            if (ingestion != null) {
                ingestion.cleanupOrphans();
            }
            rt.log.info("");
            rt.log.block(RunReport.preparation(summary, rt.ticker.nanoTime() - rt.startNanos));
            if (summary.incomplete + summary.failed + summary.uploadFailed > 0) {
                rt.log.info("Dettagli in: " + rt.outputDir.resolve(Pipeline.PREPARATION_LOG));
            }
            return 0;
        } catch (IllegalArgumentException | IllegalStateException e) {
            System.err.println(e.getMessage());
            return 2;
        } catch (Exception e) {
            System.err.println("Errore: " + e);
            return 1;
        }
    }
}
