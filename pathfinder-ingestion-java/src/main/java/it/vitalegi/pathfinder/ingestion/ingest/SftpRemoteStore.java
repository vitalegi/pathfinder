package it.vitalegi.pathfinder.ingestion.ingest;

import com.jcraft.jsch.ChannelSftp;
import com.jcraft.jsch.JSch;
import com.jcraft.jsch.JSchException;
import com.jcraft.jsch.Session;
import com.jcraft.jsch.SftpException;
import it.vitalegi.pathfinder.ingestion.config.UploadConfig;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Upload via SFTP con JSch. La connessione si apre al primo utilizzo, così un'esecuzione senza nulla
 * da caricare non tocca il server.
 */
public class SftpRemoteStore implements RemoteStore {

    /**
     * Keepalive SSH: senza risposta per KEEPALIVE_INTERVAL_MS * KEEPALIVE_COUNT_MAX la connessione si considera
     * caduta, invece di restare appesa (succede con le cadute di rete del PC o di Docker Desktop).
     */
    static final int KEEPALIVE_INTERVAL_MS = 15_000;
    static final int KEEPALIVE_COUNT_MAX = 4;

    private final UploadConfig config;
    private final Set<String> knownDirs = new HashSet<>();
    private Session session;
    private ChannelSftp sftp;

    public SftpRemoteStore(UploadConfig config) {
        this.config = config;
    }

    @Override
    public void upload(Path local, String remotePath) throws IOException {
        ChannelSftp channel = channel();
        try {
            mkdirs(channel, parentDirs(remotePath));
            // Prima su un file temporaneo, poi rename: un upload interrotto non lascia un file
            // troncato al path definitivo.
            String tmp = remotePath + ".part";
            channel.put(local.toString(), tmp);
            try {
                channel.rm(remotePath);
            } catch (SftpException e) {
                if (e.id != ChannelSftp.SSH_FX_NO_SUCH_FILE) {
                    throw e;
                }
            }
            channel.rename(tmp, remotePath);
        } catch (SftpException e) {
            throw new IOException("upload SFTP fallito per " + remotePath + ": " + e.getMessage(), e);
        }
    }

    @Override
    public boolean delete(String remotePath) throws IOException {
        try {
            channel().rm(remotePath);
            return true;
        } catch (SftpException e) {
            if (e.id == ChannelSftp.SSH_FX_NO_SUCH_FILE) {
                return false;
            }
            throw new IOException("eliminazione SFTP fallita per " + remotePath + ": " + e.getMessage(), e);
        }
    }

    /** Cartelle da creare per un file remoto: "/a/b/c.jpg" → ["/a", "/a/b"]. */
    static List<String> parentDirs(String remotePath) {
        List<String> dirs = new ArrayList<>();
        int idx = remotePath.indexOf('/', 1);
        while (idx > 0) {
            dirs.add(remotePath.substring(0, idx));
            idx = remotePath.indexOf('/', idx + 1);
        }
        return dirs;
    }

    private void mkdirs(ChannelSftp channel, List<String> dirs) throws SftpException {
        for (String dir : dirs) {
            if (knownDirs.contains(dir)) {
                continue;
            }
            try {
                channel.stat(dir);
            } catch (SftpException e) {
                if (e.id != ChannelSftp.SSH_FX_NO_SUCH_FILE) {
                    throw e;
                }
                channel.mkdir(dir);
            }
            knownDirs.add(dir);
        }
    }

    private ChannelSftp channel() throws IOException {
        if (sftp != null && sftp.isConnected()) {
            return sftp;
        }
        try {
            JSch jsch = new JSch();
            byte[] passphrase = config.sftpKeyPassphrase() == null ? null : config.sftpKeyPassphrase().getBytes(StandardCharsets.UTF_8);
            jsch.addIdentity(config.sftpKeyPath().toString(), passphrase);
            session = jsch.getSession(config.sftpUsername(), config.sftpHost(), config.sftpPort());
            if (config.knownHosts() != null) {
                jsch.setKnownHosts(config.knownHosts().toString());
                session.setConfig("StrictHostKeyChecking", "yes");
            } else {
                // Nessuna verifica della host key. Va bene per il
                // Raspberry sulla rete di casa; altrimenti impostare SFTP_KNOWN_HOSTS.
                session.setConfig("StrictHostKeyChecking", "no");
            }
            session.setServerAliveInterval(KEEPALIVE_INTERVAL_MS);
            session.setServerAliveCountMax(KEEPALIVE_COUNT_MAX);
            session.connect(30_000);
            sftp = (ChannelSftp) session.openChannel("sftp");
            sftp.connect(30_000);
            return sftp;
        } catch (JSchException e) {
            close();
            throw new IOException("connessione SFTP a " + config.sftpHost() + " fallita: " + e.getMessage(), e);
        }
    }

    @Override
    public void close() {
        if (sftp != null) {
            sftp.disconnect();
            sftp = null;
        }
        if (session != null) {
            session.disconnect();
            session = null;
        }
    }
}
