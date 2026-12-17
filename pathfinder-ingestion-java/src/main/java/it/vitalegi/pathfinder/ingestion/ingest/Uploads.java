package it.vitalegi.pathfinder.ingestion.ingest;

/** Invii chiesti dalla preparazione: subito ({@link SyncUploads}) o in un thread separato ({@link BackgroundUploads}). */
public interface Uploads {

    /** @param nanos tempo speso negli invii */
    record Stats(int uploaded, int failed, long nanos) {
    }

    /** Il thread degli invii si è fermato per un errore grave: la preparazione non deve continuare. */
    final class UploadsFailedException extends RuntimeException {
        public UploadsFailedException(Throwable cause) {
            super("thread di invio fermato: " + cause, cause);
        }
    }

    /** Chiede l'invio del media. Può aspettare se ci sono già troppi media in coda. */
    void submit(String sha256);

    /** Aspetta che tutti gli invii chiesti siano finiti. */
    Stats finish();
}
