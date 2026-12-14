package it.vitalegi.pathfinder.ingestion.cli;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Parsing manuale degli argomenti (nessuna libreria esterna). Accetta "--opt valore" e "--opt=valore". */
public final class ArgsParser {

    public enum Mode {PREPARATION, INGESTION}

    private ArgsParser() {
    }

    public static Args parse(String[] argv, Mode mode) throws UsageException {
        List<String> positional = new ArrayList<>();
        Path file = null;
        Integer limit = null;
        boolean retryFailed = false;
        boolean noUpload = false;
        boolean pruneUploadedAssets = false;
        Path envFile = null;

        for (int i = 0; i < argv.length; i++) {
            String arg = argv[i];
            if (!arg.startsWith("-")) {
                positional.add(arg);
                continue;
            }
            String name = arg;
            String inlineValue = null;
            int eq = arg.indexOf('=');
            if (arg.startsWith("--") && eq > 0) {
                name = arg.substring(0, eq);
                inlineValue = arg.substring(eq + 1);
            }
            switch (name) {
                case "-h", "--help" -> {
                    return new Args(null, null, null, null, false, false, null, false, true);
                }
                case "--file" -> {
                    String v = inlineValue != null ? inlineValue : next(argv, ++i, name);
                    file = Path.of(v);
                }
                case "--limit" -> {
                    String v = inlineValue != null ? inlineValue : next(argv, ++i, name);
                    limit = parseLimit(v);
                }
                case "--env-file" -> {
                    String v = inlineValue != null ? inlineValue : next(argv, ++i, name);
                    envFile = Path.of(v);
                }
                case "--retry-failed" -> {
                    requireMode(mode, Mode.PREPARATION, name);
                    noValue(inlineValue, name);
                    retryFailed = true;
                }
                case "--no-upload" -> {
                    requireMode(mode, Mode.PREPARATION, name);
                    noValue(inlineValue, name);
                    noUpload = true;
                }
                case "--prune-uploaded-assets" -> {
                    requireMode(mode, Mode.INGESTION, name);
                    noValue(inlineValue, name);
                    pruneUploadedAssets = true;
                }
                default -> throw new UsageException("Opzione sconosciuta: " + arg);
            }
        }
        if (positional.size() != 2) {
            throw new UsageException("Servono esattamente 2 argomenti: <source_dir> <output_dir> (trovati " + positional.size() + ")");
        }
        return new Args(Path.of(positional.get(0)), Path.of(positional.get(1)), file, limit, retryFailed, noUpload, envFile, pruneUploadedAssets, false);
    }

    public static String usage(Mode mode) {
        String main = mode == Mode.PREPARATION ? "PreparationMain" : "IngestionMain";
        StringBuilder sb = new StringBuilder();
        sb.append("Uso: java -cp pathfinder-ingestion.jar it.vitalegi.pathfinder.ingestion.").append(main) //
                .append(" <source_dir> <output_dir> [opzioni]\n\n") //
                .append("  --file <path>      elabora solo questo file sorgente\n") //
                .append("  --limit <n>        elabora al massimo n file in questa esecuzione\n") //
                .append("  --env-file <path>  file .env da leggere (default: .env nella cartella corrente, se esiste)\n");
        if (mode == Mode.PREPARATION) {
            sb.append("  --retry-failed     ritenta anche i file la cui preparation è fallita\n") //
                    .append("  --no-upload        prepara senza caricare\n");
        } else {
            sb.append("  --prune-uploaded-assets  elimina gli asset locali dei media già caricati (i manifest restano)\n");
        }
        sb.append("  -h, --help         mostra questo messaggio\n");
        return sb.toString();
    }

    private static String next(String[] argv, int i, String name) throws UsageException {
        if (i >= argv.length || argv[i].startsWith("--")) {
            throw new UsageException("Manca il valore di " + name);
        }
        return argv[i];
    }

    private static Integer parseLimit(String value) throws UsageException {
        try {
            int n = Integer.parseInt(value);
            if (n <= 0) {
                throw new UsageException("--limit deve essere maggiore di 0");
            }
            return n;
        } catch (NumberFormatException e) {
            throw new UsageException("--limit non è un numero: " + value);
        }
    }

    private static void requireMode(Mode actual, Mode expected, String name) throws UsageException {
        if (actual != expected) {
            throw new UsageException("Opzione " + name + " non disponibile qui");
        }
    }

    private static void noValue(String inlineValue, String name) throws UsageException {
        if (inlineValue != null) {
            throw new UsageException("L'opzione " + name + " non accetta valori");
        }
    }
}
