package it.vitalegi.pathfinder.ingestion.manifest;

import com.fasterxml.jackson.databind.node.ObjectNode;
import it.vitalegi.pathfinder.ingestion.Json;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class ManifestIoTest {

    static Manifest sample() {
        return new Manifest("abc", "Valmalenco/IMG_1.jpeg", "IMG_1.jpeg", "IMAGE", 46.0, 9.0, 1500.0, 1932, 2576, 2_400_000L, null, //
                "image/jpeg", "2025-07-12T18:42:00+02:00", //
                List.of(new Manifest.Asset("PREVIEW", "IMAGE", 900, 1200, 1000L, "image/jpeg", "v4/preview/abc.jpg")), //
                List.of(new Manifest.Tag("FOLDER_PATH", "Etichetta", "Album", "Valmalenco")), 4, "exif", //
                List.of(new Manifest.Failure("duration", "x")), true);
    }

    @Test
    void write_usesSameFieldNamesAndOrderAsAlreadyUploadedManifests(@TempDir Path out) throws Exception {
        ManifestIo.write(out, sample());
        ObjectNode tree = ManifestIo.readTree(out, "abc");
        List<String> names = new ArrayList<>();
        tree.fieldNames().forEachRemaining(names::add);
        assertEquals(List.of("sha256", "sourceFile", "fileName", "mediaType", "gpsLatitude", "gpsLongitude", "gpsAltitude", "width", //
                "height", "fileSize", "durationMilliseconds", "contentType", "takenAt", "mediaAssets", "tags", "pipelineVersion", //
                "_takenAtSource", "_failures", "_readyForIngestion"), names);
        assertEquals(sample(), ManifestIo.read(out, "abc"));
        assertEquals(List.of("v4/preview/abc.jpg"), ManifestIo.storagePaths(tree));
    }

    @Test
    void toPayload_stripsInternalFields_includingHandAddedOnes() {
        ObjectNode tree = Json.MAPPER.valueToTree(sample());
        tree.put("_note", "corretto a mano");
        ObjectNode payload = ManifestIo.toPayload(tree);
        payload.fieldNames().forEachRemaining(n -> assertFalse(n.startsWith("_"), n));
        assertEquals("abc", payload.get("sha256").asText());
        assertEquals(19 + 1, tree.size(), "l'originale non viene modificato");
    }
}
