package it.vitalegi.pathfinder.ingestion.metadata;

import com.fasterxml.jackson.databind.node.ObjectNode;
import it.vitalegi.pathfinder.ingestion.Json;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class TakenAtResolverTest {

    private static ObjectNode exif(String... keyValues) {
        ObjectNode node = Json.MAPPER.createObjectNode();
        for (int i = 0; i < keyValues.length; i += 2) {
            node.put(keyValues[i], keyValues[i + 1]);
        }
        return node;
    }

    @Test
    void resolve_dateTimeOriginalWithOffset() {
        var t = TakenAtResolver.resolve(exif("DateTimeOriginal", "2025:07:12 18:42:00", "OffsetTimeOriginal", "+02:00"), "IMG_1.HEIC");
        assertEquals("2025-07-12T18:42:00+02:00", t.value());
        assertEquals("exif", t.source());
    }

    @Test
    void resolve_withoutOffset_isUtcLikeExistingMedia() {
        assertEquals("2025-07-12T18:42:00+00:00", TakenAtResolver.resolve(exif("DateTimeOriginal", "2025:07:12 18:42:00"), "x.jpg").value());
        assertEquals("2025-07-12T18:42:00-05:30", TakenAtResolver.parseExifDateTime("2025:07:12 18:42:00", "-05:30"));
        assertEquals("2025-07-12T18:42:00+00:00", TakenAtResolver.parseExifDateTime("2025:07:12 18:42:00", "boh"));
    }

    @Test
    void resolve_fallsBackToCreateDateThenFilename() {
        var fromCreate = TakenAtResolver.resolve(exif("DateTimeOriginal", "0000:00:00 00:00:00", "CreateDate", "2024:01:02 03:04:05"), "x.mov");
        assertEquals("2024-01-02T03:04:05+00:00", fromCreate.value());

        var fromName = TakenAtResolver.resolve(exif(), "20220812_123832659_iOS.heic");
        assertEquals("2022-08-12T12:38:32+00:00", fromName.value());
        assertEquals("filename", fromName.source());
    }

    @Test
    void parseDateFromFilename_patterns() {
        assertEquals("2023-05-06T07:08:09+00:00", TakenAtResolver.parseDateFromFilename("PXL_20230506_070809123.jpg"));
        assertEquals("2023-05-06T00:00:00+00:00", TakenAtResolver.parseDateFromFilename("IMG-2023-05-06-WA0001.jpg"));
        // data impossibile con l'orario: si passa al pattern solo data
        assertEquals("2023-05-06T00:00:00+00:00", TakenAtResolver.parseDateFromFilename("20230506_996699.jpg"));
        assertNull(TakenAtResolver.parseDateFromFilename("IMG_1234.HEIC"));
        assertNull(TakenAtResolver.resolve(exif(), "IMG_1234.HEIC"));
    }
}
