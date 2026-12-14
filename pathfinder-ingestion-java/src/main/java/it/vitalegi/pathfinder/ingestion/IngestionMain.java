package it.vitalegi.pathfinder.ingestion;

import it.vitalegi.pathfinder.ingestion.cli.Args;
import it.vitalegi.pathfinder.ingestion.cli.ArgsParser;
import it.vitalegi.pathfinder.ingestion.cli.UsageException;
import it.vitalegi.pathfinder.ingestion.config.EnvConfig;
import it.vitalegi.pathfinder.ingestion.prep.SourceScanner;
import it.vitalegi.pathfinder.ingestion.state.StateRecord;

import java.util.List;

/**
 * Carica i media preparati e non ancora caricati: quelli rimasti indietro, gli upload falliti e i
 * manifest incompleti corretti a mano. Infine elimina dal server gli asset delle versioni precedenti e, con
 * --prune-uploaded-assets, gli asset locali dei media già caricati.
 */
public final class IngestionMain {

    private IngestionMain() {
    }

    public static void main(String[] argv) {
        System.exit(run(argv));
    }

    static int run(String[] argv) {
        Args args;
        try {
            args = ArgsParser.parse(argv, ArgsParser.Mode.INGESTION);
        } catch (UsageException e) {
            System.err.println(e.getMessage() + "\n\n" + ArgsParser.usage(ArgsParser.Mode.INGESTION));
            return 2;
        }
        if (args.help()) {
            System.out.println(ArgsParser.usage(ArgsParser.Mode.INGESTION));
            return 0;
        }
        try (PipelineContext rt = new PipelineContext(args.sourceDir(), args.outputDir(), Pipeline.INGESTION_LOG)) {
            EnvConfig env = EnvConfig.load(args.envFile(), System.getenv());
            if (!env.missingUploadKeys().isEmpty()) {
                System.err.println("Config mancante: " + String.join(", ", env.missingUploadKeys()));
                return 2;
            }
            var ingestion = rt.ingestion(env.uploadConfig());

            List<String> shas;
            if (args.file() != null) {
                String path = SourceScanner.single(rt.sourceDir, args.file()).relativePath();
                StateRecord record = rt.state.get(path).orElseThrow(() -> //
                        new IllegalStateException("Nessuno stato per " + path + ": esegui prima PreparationMain"));
                shas = List.of(record.sha256());
            } else {
                shas = ingestion.pendingSha256();
            }
            rt.log.info("Media da caricare: " + shas.size() + " (pipeline v" + Pipeline.VERSION + ")");

            var summary = ingestion.run(shas, args.limit());
            ingestion.cleanupOrphans();
            if (args.pruneUploadedAssets()) {
                ingestion.pruneUploadedAssets();
            }
            rt.log.info(String.format("%nCompletato. Caricati: %d, falliti: %d, in attesa di correzione: %d.", //
                    summary.uploaded(), summary.failed(), summary.notReady()));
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
