package it.vitalegi.pathfinder.ingestion.state;

/**
 * Stato di un file sorgente, una riga di state.jsonl.
 *
 * @param path           path relativo alla cartella sorgente, con "/" come separatore
 * @param size           dimensione in byte al momento dell'elaborazione
 * @param lastModified   data di ultima modifica (epoch millis) al momento dell'elaborazione
 * @param sha256         hash del contenuto: identità del media nel backend
 * @param version        versione di pipeline con cui è stato elaborato
 * @param status         stato corrente
 * @param assetsUploaded true se gli asset di questo sha256 alla versione corrente sono già sul server
 * @param updatedAt      istante dell'ultimo aggiornamento (ISO-8601)
 * @param message        dettaglio dell'ultimo errore, se presente
 */
public record StateRecord(String path, long size, long lastModified, String sha256, int version, Status status,
                          boolean assetsUploaded, String updatedAt, String message) {

    /** Stesso path, dimensione e data di modifica: il file non è cambiato, si può saltare senza aprirlo. */
    public boolean sameFingerprint(String otherPath, long otherSize, long otherLastModified) {
        return path.equals(otherPath) && size == otherSize && lastModified == otherLastModified;
    }

    public StateRecord withStatus(Status newStatus, boolean newAssetsUploaded, String newUpdatedAt, String newMessage) {
        return new StateRecord(path, size, lastModified, sha256, version, newStatus, newAssetsUploaded, newUpdatedAt, newMessage);
    }
}
