package it.vitalegi.pathfinder.ingestion.state;

/** Stato di un file sorgente nella pipeline. */
public enum Status {
    /** Asset e manifest pronti, da caricare. */
    PREPARED,
    /** Metadati incompleti (es. data di scatto): manifest parziale, si carica solo dopo la correzione manuale. */
    INCOMPLETE,
    /** Generazione degli asset fallita: si ritenta solo con --retry-failed. */
    PREP_FAILED,
    /** Upload SFTP o chiamata all'API falliti: l'ingestion ritenta. */
    UPLOAD_FAILED,
    /** Caricato alla versione di pipeline indicata nel record. */
    UPLOADED;

    public boolean isPendingUpload() {
        return this == PREPARED || this == UPLOAD_FAILED || this == INCOMPLETE;
    }
}
