package it.vitalegi.pathfinder.ingestion.metadata;

import com.fasterxml.jackson.databind.node.ObjectNode;
import it.vitalegi.pathfinder.ingestion.Json;
import it.vitalegi.pathfinder.ingestion.manifest.Manifest.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TagBuilderTest {

    @Test
    void albumsFromPath_skipsYearAndMonthFolders() {
        assertEquals(List.of("Viaggi", "Valmalenco"), TagBuilder.albumsFromPath("2021/Viaggi/2021-07/20210000/Valmalenco/IMG_1.jpg"));
        assertEquals(List.of(), TagBuilder.albumsFromPath("IMG_1.jpg"));
        assertTrue(TagBuilder.isExcludedAlbumFolder("2020"));
        assertFalse(TagBuilder.isExcludedAlbumFolder("2020 Natale"));
    }

    @Test
    void albumsFromPaths_unionWithoutDuplicates() {
        var albums = TagBuilder.albumsFromPaths("Valmalenco/IMG_1.jpg", List.of("Z Montagna/IMG_1.jpg", "A Estate/Valmalenco/IMG_1.jpg"));
        assertEquals(List.of("Valmalenco", "A Estate", "Z Montagna"), albums);
    }

    @Test
    void folderTags_singleAlbumTag() {
        assertEquals(List.of(new Tag("FOLDER_PATH", "Etichetta", "Album", "Valmalenco")), TagBuilder.folderTags(List.of("Valmalenco")));
    }

    @Test
    void exifTags_skipMappedAndEmptyFields_andKeepExistingFormatting() {
        ObjectNode exif = Json.MAPPER.createObjectNode();
        exif.put("SourceFile", "/app/input/x.jpg");
        exif.put("DateTimeOriginal", "2025:07:12 18:42:00");
        exif.put("GPSLatitude", 46.2);
        exif.put("Make", "Apple");
        exif.put("FNumber", 1.78);
        exif.put("ISO", 64);
        exif.put("MIMEType", "image/heic");
        exif.put("LensModel", "");
        exif.putNull("HDR");

        assertEquals(List.of( //
                new Tag("FILE_METADATA", "EXIF", "make", "Apple"), //
                new Tag("FILE_METADATA", "EXIF", "fNumber", "1.78"), //
                new Tag("FILE_METADATA", "EXIF", "iso", "64"), //
                new Tag("FILE_METADATA", "EXIF", "mimeType", "image/heic")), TagBuilder.exifTags(exif));
    }
}
