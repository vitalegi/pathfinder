package it.vitalegi.pathfinder.ingestion.ingest;

import java.io.Closeable;
import java.io.IOException;
import java.nio.file.Path;

/** Storage remoto dei media (SFTP sul Raspberry). */
public interface RemoteStore extends Closeable {

    /** Carica il file, creando le cartelle mancanti e sostituendo un eventuale file esistente. */
    void upload(Path local, String remotePath) throws IOException;

    /** Elimina il file; false se non esisteva. */
    boolean delete(String remotePath) throws IOException;
}
