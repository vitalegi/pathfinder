package it.vitalegi.pathfinder.ingestion.config;

import java.nio.file.Path;

/** Configurazione per l'upload: API di ingest e SFTP verso il Raspberry. */
public record UploadConfig(String apiUrl, String apiKey, String sftpHost, int sftpPort, String sftpUsername,
                           Path sftpKeyPath, String sftpKeyPassphrase, String remoteBaseDir, Path knownHosts) {

    @Override
    public String toString() {
        // niente segreti nei log
        return "UploadConfig[apiUrl=" + apiUrl + ", sftp=" + sftpUsername + "@" + sftpHost + ":" + sftpPort //
                + ", remoteBaseDir=" + remoteBaseDir + "]";
    }
}
