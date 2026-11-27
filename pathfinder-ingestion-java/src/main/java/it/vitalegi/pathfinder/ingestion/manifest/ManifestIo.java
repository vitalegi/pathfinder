package it.vitalegi.pathfinder.ingestion.manifest;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import it.vitalegi.pathfinder.ingestion.Json;
import it.vitalegi.pathfinder.ingestion.Pipeline;
import it.vitalegi.pathfinder.ingestion.state.AtomicFiles;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Lettura e scrittura dei manifest in output_dir/metadata. */
public final class ManifestIo {

    private ManifestIo() {
    }

    public static Path path(Path outputDir, String sha256) {
        return outputDir.resolve(Pipeline.METADATA_DIR).resolve(sha256 + ".json");
    }

    /** Scrittura atomica (file temporaneo + rename): un crash non lascia mai un manifest troncato. */
    public static void write(Path outputDir, Manifest manifest) throws IOException {
        byte[] bytes = Json.MAPPER.writerWithDefaultPrettyPrinter().writeValueAsBytes(manifest);
        AtomicFiles.write(path(outputDir, manifest.sha256()), bytes);
    }

    public static Manifest read(Path outputDir, String sha256) throws IOException {
        return Json.MAPPER.readValue(path(outputDir, sha256).toFile(), Manifest.class);
    }

    /** Il manifest come albero JSON, così come si trova su disco (può essere stato corretto a mano). */
    public static ObjectNode readTree(Path outputDir, String sha256) throws IOException {
        JsonNode node = Json.MAPPER.readTree(path(outputDir, sha256).toFile());
        if (node == null || !node.isObject()) {
            throw new IOException("il manifest non è un oggetto JSON");
        }
        return (ObjectNode) node;
    }

    /** Copia senza i campi di servizio ("_..."), da inviare al backend. */
    public static ObjectNode toPayload(ObjectNode manifest) {
        ObjectNode copy = manifest.deepCopy();
        List<String> internal = new ArrayList<>();
        Iterator<String> names = copy.fieldNames();
        while (names.hasNext()) {
            String name = names.next();
            if (name.startsWith("_")) {
                internal.add(name);
            }
        }
        copy.remove(internal);
        return copy;
    }

    /** storagePath di tutti gli asset del manifest. */
    public static List<String> storagePaths(JsonNode manifest) {
        List<String> paths = new ArrayList<>();
        for (JsonNode asset : manifest.path("mediaAssets")) {
            String p = asset.path("storagePath").asText(null);
            if (p != null) {
                paths.add(p);
            }
        }
        return paths;
    }
}
