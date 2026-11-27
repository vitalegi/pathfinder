package it.vitalegi.pathfinder.ingestion.testutil;

import it.vitalegi.pathfinder.ingestion.prep.Hasher;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** SHA-256 reale, con il conteggio dei file letti. */
public class CountingHasher implements Hasher {

    public final List<Path> hashed = new ArrayList<>();

    @Override
    public String sha256(Path file) throws IOException {
        hashed.add(file);
        return Hasher.SHA256.sha256(file);
    }
}
