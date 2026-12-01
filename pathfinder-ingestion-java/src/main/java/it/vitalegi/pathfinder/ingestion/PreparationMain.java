package it.vitalegi.pathfinder.ingestion;

import it.vitalegi.pathfinder.ingestion.cli.Args;
import it.vitalegi.pathfinder.ingestion.cli.ArgsParser;
import it.vitalegi.pathfinder.ingestion.cli.UsageException;
import it.vitalegi.pathfinder.ingestion.config.EnvConfig;
import it.vitalegi.pathfinder.ingestion.ingest.IngestionService;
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
            IngestionService uploader = null;
            if (args.noUpload()) {
                rt.log.info("Upload disattivato (--no-upload): i file preparati si caricano con IngestionMain.");
            } else if (!env.missingUploadKeys().isEmpty()) {
                rt.log.info("Upload disattivato, config mancante: " + String.join(", ", env.missingUploadKeys()) //
                        + ". I file preparati si caricano poi con IngestionMain.");
            } else {
                uploader = rt.ingestion(env.uploadConfig());
            }

            List<SourceFile> files = args.file() != null //
                    ? List.of(SourceScanner.single(rt.sourceDir, args.file())) //
                    : SourceScanner.scan(rt.sourceDir);
            rt.log.info("File trovati: " + files.size() + " (pipeline v" + Pipeline.VERSION + ")");

            var preparer = new Preparer(new ExternalMediaTools(new SystemProcessRunner(30)), rt.outputDir);
            var service = new PreparationService(rt.sourceDir, rt.outputDir, rt.state, rt.cleanup, preparer, Hasher.SHA256, rt.log, rt.clock, uploader);
            var summary = service.run(files, args.limit(), args.retryFailed());

            if (uploader != null) {
                uploader.cleanupOrphans();
            }
            rt.log.info(String.format("%nCompletato. Preparati: %d, incompleti: %d, falliti: %d, riusati: %d, già aggiornati: %d. Caricati: %d, upload falliti: %d.", //
                    summary.prepared, summary.incomplete, summary.failed, summary.reused, summary.skipped, summary.uploaded, summary.uploadFailed));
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
