package it.vitalegi.pathfinder.service;

import it.vitalegi.pathfinder.repository.MediaAssetRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;

/** File degli asset nella cartella dei media (la stessa servita dal media server). */
@ApplicationScoped
public class MediaFileStore {

    @Inject
    Logger log;
    @ConfigProperty(name = "media.local.dir")
    Path mediaLocalDir;
    @Inject
    MediaAssetRepository mediaAssetRepository;

    /**
     * Cancella i file che nessun asset usa più. Un errore su un file viene registrato e non ferma gli altri: al
     * massimo resta un file orfano sul disco.
     */
    public void deleteUnused(Collection<String> storagePaths) {
        for (var storagePath : storagePaths) {
            if (storagePath == null || storagePath.isBlank() || mediaAssetRepository.isStoragePathUsed(storagePath)) {
                continue;
            }
            var file = mediaLocalDir.resolve(storagePath).normalize();
            if (!file.startsWith(mediaLocalDir.normalize())) {
                log.warnf("Not deleting %s: path outside media directory", storagePath);
                continue;
            }
            try {
                if (Files.deleteIfExists(file)) {
                    log.infof("Deleted file %s", storagePath);
                }
            } catch (IOException e) {
                log.errorf(e, "Cannot delete file %s", storagePath);
            }
        }
    }
}
