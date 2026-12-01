package it.vitalegi.pathfinder.ingestion.cli;

/** Argomenti da riga di comando non validi. */
public class UsageException extends Exception {
    public UsageException(String message) {
        super(message);
    }
}
