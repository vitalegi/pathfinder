package it.vitalegi.pathfinder.service;

import it.vitalegi.pathfinder.constant.Kind;
import it.vitalegi.pathfinder.constant.MediaAssetType;
import it.vitalegi.pathfinder.dto.MediaAssetDto;
import it.vitalegi.pathfinder.dto.MediaDto;
import it.vitalegi.pathfinder.repository.MediaAssetRepository;
import it.vitalegi.pathfinder.repository.MediaRepository;
import jakarta.ws.rs.NotFoundException;
import org.jboss.logging.Logger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MediaDownloadServiceTest {

    @TempDir
    Path mediaDir;
    MediaDownloadService service;
    final UUID mediaId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new MediaDownloadService();
        service.log = Logger.getLogger(MediaDownloadServiceTest.class);
        service.mediaLocalDir = mediaDir;
        service.mediaAssetRepository = mock(MediaAssetRepository.class);
        service.mediaRepository = mock(MediaRepository.class);
    }

    private void givenMedia(String filename, String storagePath, String contentType) {
        var asset = new MediaAssetDto(mediaId, UUID.randomUUID(), MediaAssetType.ORIGINAL, Kind.IMAGE, 10, 10, 3L, contentType, storagePath, null);
        var media = new MediaDto(mediaId, filename, Kind.IMAGE, null, null, null, null, 10, 10, 3L, null, contentType);
        when(service.mediaAssetRepository.findByMediaIdsAndType(List.of(mediaId), MediaAssetType.ORIGINAL)).thenReturn(List.of(asset));
        when(service.mediaRepository.findByMediaIds(List.of(mediaId))).thenReturn(List.of(media));
    }

    @Test
    void singleFile_returnsTheOriginalWithTheNameOfTheSourceAndTheExtensionOfTheConvertedFile() throws Exception {
        // given
        Files.createDirectories(mediaDir.resolve("original"));
        Files.writeString(mediaDir.resolve("original/abc.jpg"), "jpg");
        givenMedia("IMG_1.HEIC", "original/abc.jpg", "image/jpeg");
        // when
        var file = service.singleFile(mediaId);
        // then
        assertEquals(mediaDir.resolve("original/abc.jpg"), file.path());
        assertEquals("IMG_1.jpg", file.filename());
        assertEquals("image/jpeg", file.contentType());
    }

    @Test
    void singleFile_missingFileOnDisk_notFound() {
        // given
        givenMedia("IMG_1.HEIC", "original/missing.jpg", "image/jpeg");
        // when / then
        assertThrows(NotFoundException.class, () -> service.singleFile(mediaId));
    }

    @Test
    void singleFile_pathOutsideTheMediaDirectory_notFound() throws Exception {
        // given
        Files.writeString(mediaDir.getParent().resolve("secret.jpg"), "x");
        givenMedia("IMG_1.HEIC", "../secret.jpg", "image/jpeg");
        // when / then
        assertThrows(NotFoundException.class, () -> service.singleFile(mediaId));
    }
}
