package it.vitalegi.pathfinder.ingestion.metadata;

import com.fasterxml.jackson.databind.JsonNode;
import it.vitalegi.pathfinder.ingestion.Pipeline;
import it.vitalegi.pathfinder.ingestion.manifest.Manifest.Tag;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/** Tag del manifest: album dalle cartelle ed EXIF. */
public final class TagBuilder {

    private TagBuilder() {
    }

    public static boolean isExcludedAlbumFolder(String folderName) {
        return Pipeline.EXCLUDED_ALBUM_FOLDER_PATTERNS.stream().anyMatch(p -> p.matcher(folderName).matches());
    }

    /** Album dal path relativo ("Viaggi/2021/Valmalenco/IMG_1.jpg" → [Viaggi, Valmalenco]). */
    public static List<String> albumsFromPath(String relativePath) {
        String[] parts = relativePath.split("/");
        List<String> albums = new ArrayList<>();
        for (int i = 0; i < parts.length - 1; i++) {
            if (!parts[i].isEmpty() && !isExcludedAlbumFolder(parts[i])) {
                albums.add(parts[i]);
            }
        }
        return albums;
    }

    /**
     * Album di tutti i path in cui si trova lo stesso contenuto: prima quelli del path corrente, poi gli altri
     * in ordine di path. Senza duplicati (violerebbero UNIQUE(media_id, tag_id, value) nel backend).
     */
    public static List<String> albumsFromPaths(String currentPath, Collection<String> otherPaths) {
        LinkedHashSet<String> albums = new LinkedHashSet<>(albumsFromPath(currentPath));
        otherPaths.stream().sorted().forEach(p -> albums.addAll(albumsFromPath(p)));
        return List.copyOf(albums);
    }

    /**
     * Un solo tag namespace=Etichetta, name=Album con un valore per cartella: con tag diversi per ogni
     * cartella, selezionarne due nel filtro le metterebbe in AND invece che in OR.
     */
    public static List<Tag> folderTags(List<String> albums) {
        return albums.stream().map(a -> new Tag(Pipeline.SOURCE_FOLDER_PATH, Pipeline.ALBUM_NAMESPACE, Pipeline.ALBUM_NAME, a)).toList();
    }

    /** Ogni campo EXIF senza una colonna dedicata in Media diventa un tag (valori vuoti esclusi). */
    public static List<Tag> exifTags(JsonNode exif) {
        List<Tag> tags = new ArrayList<>();
        Iterator<Map.Entry<String, JsonNode>> fields = exif.fields();
        while (fields.hasNext()) {
            var field = fields.next();
            JsonNode value = field.getValue();
            if (Pipeline.EXIF_FIELDS_MAPPED_TO_MEDIA.contains(field.getKey()) || value == null || value.isNull()) {
                continue;
            }
            String text = value.isValueNode() ? value.asText() : value.toString();
            if (text.isEmpty()) {
                continue;
            }
            tags.add(new Tag(Pipeline.SOURCE_FILE_METADATA, Pipeline.EXIF_NAMESPACE, CamelCase.toStrictCamelCase(field.getKey()), text));
        }
        return tags;
    }

    public static boolean isFolderTag(Tag tag) {
        return Pipeline.SOURCE_FOLDER_PATH.equals(tag.source());
    }
}
