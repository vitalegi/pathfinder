package it.vitalegi.pathfinder.ingestion.testutil;

import it.vitalegi.pathfinder.ingestion.ingest.RemoteStore;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Storage remoto in memoria: remotePath → file locale caricato. */
public class FakeRemoteStore implements RemoteStore {

    public final Map<String, Path> files = new LinkedHashMap<>();
    public final List<String> deleted = new ArrayList<>();
    public int uploads;
    /** Fallisce l'upload n-esimo (1-based); 0 = mai. */
    public int failOnUpload;
    /** Eseguito a ogni upload, ad esempio per far avanzare il tempo. */
    public Runnable onUpload = () -> {
    };

    @Override
    public void upload(Path local, String remotePath) throws IOException {
        uploads++;
        onUpload.run();
        if (uploads == failOnUpload) {
            throw new IOException("upload SFTP fallito per " + remotePath + ": connection reset");
        }
        files.put(remotePath, local);
    }

    @Override
    public boolean delete(String remotePath) {
        deleted.add(remotePath);
        return files.remove(remotePath) != null;
    }

    @Override
    public void close() {
    }
}
