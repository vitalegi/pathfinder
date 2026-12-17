package it.vitalegi.pathfinder.service;

import it.vitalegi.pathfinder.constant.MediaAssetType;
import it.vitalegi.pathfinder.dto.MediaDto;
import it.vitalegi.pathfinder.repository.MediaAssetRepository;
import it.vitalegi.pathfinder.repository.MediaRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.NotFoundException;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.channels.Channels;
import java.nio.channels.FileChannel;
import java.nio.channels.WritableByteChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.UUID;
import java.util.zip.Deflater;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@ApplicationScoped
public class MediaDownloadService {

    @Inject
    Logger log;
    @ConfigProperty(name = "media.local.dir")
    Path mediaLocalDir;
    @Inject
    MediaAssetRepository mediaAssetRepository;
    @Inject
    MediaRepository mediaRepository;

    /** File da scaricare così com'è: path su disco, nome per il browser, content type. */
    public record DownloadFile(Path path, String filename, String contentType) {
    }

    /**
     * L'originale convertito di un solo media, senza zip. Il nome è quello del file sorgente con l'estensione del
     * file convertito (IMG_1.HEIC → IMG_1.jpg).
     */
    public DownloadFile singleFile(UUID mediaId) {
        var asset = mediaAssetRepository.findByMediaIdsAndType(List.of(mediaId), MediaAssetType.ORIGINAL).stream() //
                .findFirst().orElseThrow(() -> new NotFoundException("Missing asset for " + mediaId));
        var media = mediaRepository.findByMediaIds(List.of(mediaId)).stream() //
                .findFirst().orElseThrow(() -> new NotFoundException("Missing media for " + mediaId));
        var filePath = mediaLocalDir.resolve(asset.storagePath()).normalize();
        if (!filePath.startsWith(mediaLocalDir.normalize())) {
            log.warnf("Asset %s: path outside media directory (%s)", asset.mediaAssetId(), filePath);
            throw new NotFoundException("Missing file for " + mediaId);
        }
        if (!Files.isRegularFile(filePath)) {
            log.warnf("Asset %s: file not found (%s)", asset.mediaAssetId(), filePath);
            throw new NotFoundException("Missing file for " + mediaId);
        }
        return new DownloadFile(filePath, downloadName(media.filename(), asset.storagePath()), asset.contentType());
    }

    private static String downloadName(String sourceName, String storagePath) {
        String base = sourceName == null || sourceName.isBlank() ? "media" : sourceName;
        int dot = base.lastIndexOf('.');
        if (dot > 0) {
            base = base.substring(0, dot);
        }
        int extDot = storagePath.lastIndexOf('.');
        return extDot >= 0 && extDot > storagePath.lastIndexOf('/') ? base + storagePath.substring(extDot) : base;
    }

    public void writeZip(List<UUID> mediaIds, OutputStream out) {
        var originals = mediaAssetRepository.findByMediaIdsAndType(mediaIds, MediaAssetType.ORIGINAL);
        var allMedia = mediaRepository.findByMediaIds(mediaIds);

        try (var zos = new ZipOutputStream(out)) {
            // jpg/mp4 already compressed
            zos.setLevel(Deflater.NO_COMPRESSION);

            var zipChannel = Channels.newChannel(zos);

            for (var i = 0; i < mediaIds.size(); i++) {
                var mediaId = mediaIds.get(i);
                var asset = originals.stream().filter(e -> e.mediaId().equals(mediaId)).findFirst().orElseThrow(() -> new NotFoundException("Missing asset for " + mediaId));
                var media = allMedia.stream().filter(e -> e.mediaId().equals(mediaId)).findFirst().orElseThrow(() -> new NotFoundException("Missing media for " + mediaId));

                var filePath = mediaLocalDir.resolve(asset.storagePath()).normalize();
                if (!filePath.startsWith(mediaLocalDir)) {
                    log.warnf("Skip asset %s: path outside media directory (%s)", asset.mediaAssetId(), filePath);
                    continue;
                }
                if (!Files.isRegularFile(filePath)) {
                    log.warnf("Skip asset %s: file not found (%s)", asset.mediaAssetId(), filePath);
                    continue;
                }

                zos.putNextEntry(new ZipEntry(buildEntryName(i, media)));
                copyFileToChannel(filePath, zipChannel);
                zos.closeEntry();
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private void copyFileToChannel(Path filePath, WritableByteChannel target) throws IOException {
        try (FileChannel source = FileChannel.open(filePath, StandardOpenOption.READ)) {
            long size = source.size();
            long transferred = 0;
            while (transferred < size) {
                long count = source.transferTo(transferred, size - transferred, target);
                if (count <= 0) {
                    // il target non sta consumando (raro, ma evita un loop infinito):
                    // fallback su un buffer fisso invece di bloccare indefinitamente
                    transferred += copyRemainingWithBuffer(source, transferred, target);
                    break;
                }
                transferred += count;
            }
        }
    }

    private long copyRemainingWithBuffer(FileChannel source, long position, WritableByteChannel target) throws IOException {
        ByteBuffer buffer = ByteBuffer.allocateDirect(64 * 1024); // 64KB fissi, indipendenti dalla size del file
        long total = 0;
        source.position(position);
        int read;
        while ((read = source.read(buffer)) != -1) {
            buffer.flip();
            while (buffer.hasRemaining()) {
                target.write(buffer);
            }
            buffer.clear();
            total += read;
        }
        return total;
    }

    private String buildEntryName(int index, MediaDto media) {
        return leftPad("" + index, 3) + "_" + media.filename();
    }

    private String leftPad(String value, int len) {
        var sb = new StringBuilder(value);
        while (sb.length() < len) {
            sb.insert(0, "0");
        }
        return sb.toString();
    }
}
