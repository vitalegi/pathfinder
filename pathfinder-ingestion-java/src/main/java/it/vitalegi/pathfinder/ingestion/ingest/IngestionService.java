package it.vitalegi.pathfinder.ingestion.ingest;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import it.vitalegi.pathfinder.ingestion.Pipeline;
import it.vitalegi.pathfinder.ingestion.log.EventLog;
import it.vitalegi.pathfinder.ingestion.log.Ticker;
import it.vitalegi.pathfinder.ingestion.manifest.ManifestIo;
import it.vitalegi.pathfinder.ingestion.state.CleanupEntry;
import it.vitalegi.pathfinder.ingestion.state.CleanupStore;
import it.vitalegi.pathfinder.ingestion.state.ShaLocks;
import it.vitalegi.pathfinder.ingestion.state.StateRecord;
import it.vitalegi.pathfinder.ingestion.state.StateStore;
import it.vitalegi.pathfinder.ingestion.state.Status;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Caricamento dei media preparati: asset via SFTP, poi manifest all'API. L'unità è lo sha256: più file
 * sorgente con lo stesso contenuto producono un solo media nel backend.
 */
public class IngestionService implements Uploader {

    /** @param uploadNanos tempo speso negli invii */
    public record Summary(int uploaded, int failed, int notReady, long uploadNanos) {
    }

    private final Path sourceDir;
    private final Path outputDir;
    private final StateStore state;
    private final CleanupStore cleanup;
    private final RemoteStore remote;
    private final IngestApi api;
    private final String remoteBaseDir;
    private final EventLog log;
    private final Clock clock;
    private final Ticker ticker;
    private final ShaLocks locks;

    public IngestionService(Path sourceDir, Path outputDir, StateStore state, CleanupStore cleanup, RemoteStore remote,
                            IngestApi api, String remoteBaseDir, EventLog log, Clock clock, Ticker ticker, ShaLocks locks) {
        this.sourceDir = sourceDir;
        this.outputDir = outputDir;
        this.state = state;
        this.cleanup = cleanup;
        this.remote = remote;
        this.api = api;
        this.remoteBaseDir = remoteBaseDir.endsWith("/") ? remoteBaseDir.substring(0, remoteBaseDir.length() - 1) : remoteBaseDir;
        this.log = log;
        this.clock = clock;
        this.ticker = ticker;
        this.locks = locks;
    }

    /** Media da caricare (preparati, falliti, incompleti eventualmente corretti a mano), uno per sha256. */
    public List<String> pendingSha256() {
        Set<String> shas = new LinkedHashSet<>();
        state.all().stream() //
                .filter(r -> r.version() == Pipeline.VERSION && r.status().isPendingUpload()) //
                .sorted((a, b) -> a.path().compareTo(b.path())) //
                .forEach(r -> shas.add(r.sha256()));
        return new ArrayList<>(shas);
    }

    public Summary run(List<String> sha256s, Integer limit) {
        int uploaded = 0;
        int failed = 0;
        int notReady = 0;
        int attempts = 0;
        long nanos = 0;
        for (String sha : sha256s) {
            if (limit != null && attempts >= limit) {
                log.info("\nLimite di " + limit + " media raggiunto, mi fermo qui (rilancia per continuare).");
                break;
            }
            long start = ticker.nanoTime();
            Outcome outcome = ingest(sha);
            nanos += ticker.nanoTime() - start;
            switch (outcome) {
                case UPLOADED -> uploaded++;
                case FAILED -> failed++;
                case NOT_READY -> notReady++;
                case NOTHING_TO_DO -> {
                    continue;
                }
            }
            attempts++;
        }
        return new Summary(uploaded, failed, notReady, nanos);
    }

    @Override
    public Outcome upload(String sha256) {
        return ingest(sha256);
    }

    public enum Outcome {UPLOADED, FAILED, NOT_READY, NOTHING_TO_DO}

    Outcome ingest(String sha256) {
        // stato e manifest del media non devono cambiare mentre si caricano (duplicati preparati nel frattempo)
        var lock = locks.of(sha256);
        lock.lock();
        try {
            return ingestLocked(sha256);
        } finally {
            lock.unlock();
        }
    }

    private Outcome ingestLocked(String sha256) {
        List<StateRecord> current = state.bySha(sha256).stream().filter(r -> r.version() == Pipeline.VERSION).toList();
        List<StateRecord> pending = current.stream().filter(r -> r.status().isPendingUpload()).toList();
        if (pending.isEmpty()) {
            return Outcome.NOTHING_TO_DO;
        }
        String file = pending.getFirst().path();
        log.info("[upload] " + file + " (" + sha256 + ")");

        ObjectNode manifest;
        try {
            manifest = ManifestIo.readTree(outputDir, sha256);
        } catch (IOException e) {
            return fail(pending, sha256, "manifest mancante o non valido: " + e.getMessage());
        }
        if (!manifest.path("_readyForIngestion").asBoolean(false)) {
            log.event("not-ready", file, sha256, "manifest non pronto per l'ingestion: correggilo e imposta _readyForIngestion a true");
            return Outcome.NOT_READY;
        }

        boolean uploadAssets = !pending.stream().allMatch(StateRecord::assetsUploaded);
        List<String> uploaded = new ArrayList<>();
        if (uploadAssets) {
            String error = uploadAssets(manifest, uploaded);
            if (error != null) {
                rollback(uploaded, sha256, file);
                return fail(pending, sha256, error);
            }
        }

        var response = api.send(ManifestIo.toPayload(manifest));
        if (!response.ok()) {
            rollback(uploaded, sha256, file);
            return fail(pending, sha256, response.error());
        }

        String now = clock.instant().toString();
        List<StateRecord> done = current.stream().map(r -> r.withStatus(Status.UPLOADED, true, now, null)).toList();
        try {
            state.putAll(done);
        } catch (IOException e) {
            log.event("state", file, sha256, "caricato, ma impossibile aggiornare lo stato: " + e.getMessage());
        }
        log.info("  [OK] " + file);
        deleteLocalAssets(manifest, sha256, file);
        return Outcome.UPLOADED;
    }

    /**
     * Elimina subito le copie locali degli asset appena caricati, per liberare spazio. Il manifest resta (riuso per
     * file spostati o duplicati, cleanup dopo un cambio di versione). L'originale non ha una copia locale.
     */
    private void deleteLocalAssets(JsonNode manifest, String sha256, String file) {
        if (!assetsNoLongerNeeded(sha256)) {
            return;
        }
        for (JsonNode asset : manifest.path("mediaAssets")) {
            String storagePath = asset.path("storagePath").asText(null);
            if (storagePath == null || "ORIGINAL".equals(asset.path("mediaAssetType").asText())) {
                continue;
            }
            Path local = outputDir.resolve(storagePath).normalize();
            if (!local.startsWith(outputDir)) {
                continue;
            }
            try {
                Files.deleteIfExists(local);
            } catch (IOException e) {
                log.event("prune", file, sha256, "impossibile eliminare " + local + ": " + e.getMessage());
            }
        }
    }

    /** @return messaggio d'errore, o null se tutti gli asset sono stati caricati */
    private String uploadAssets(JsonNode manifest, List<String> uploaded) {
        for (JsonNode asset : manifest.path("mediaAssets")) {
            String storagePath = asset.path("storagePath").asText(null);
            if (storagePath == null) {
                return "asset senza storagePath nel manifest";
            }
            // ORIGINAL non ha una copia locale: si legge il file sorgente
            Path local = "ORIGINAL".equals(asset.path("mediaAssetType").asText()) //
                    ? sourceDir.resolve(manifest.path("sourceFile").asText()) //
                    : outputDir.resolve(storagePath);
            if (!Files.isRegularFile(local)) {
                return "asset mancante su disco: " + local;
            }
            String remotePath = remotePath(storagePath);
            try {
                remote.upload(local, remotePath);
                uploaded.add(remotePath);
            } catch (IOException e) {
                return e.getMessage();
            }
        }
        return null;
    }

    /** Dopo un fallimento si eliminano gli asset caricati in questo tentativo, per non lasciare orfani. */
    private void rollback(List<String> uploaded, String sha256, String file) {
        for (String remotePath : uploaded) {
            try {
                remote.delete(remotePath);
            } catch (IOException e) {
                log.event("rollback", file, sha256, "impossibile eliminare " + remotePath + ": " + e.getMessage());
            }
        }
    }

    private Outcome fail(List<StateRecord> pending, String sha256, String error) {
        String file = pending.getFirst().path();
        log.event("upload", file, sha256, error);
        String now = clock.instant().toString();
        // un manifest incompleto resta tale: deve ancora essere corretto a mano
        List<StateRecord> failed = pending.stream() //
                .map(r -> r.withStatus(r.status() == Status.INCOMPLETE ? Status.INCOMPLETE : Status.UPLOAD_FAILED, r.assetsUploaded(), now, error)) //
                .toList();
        try {
            state.putAll(failed);
        } catch (IOException e) {
            log.event("state", file, sha256, "impossibile aggiornare lo stato: " + e.getMessage());
        }
        return Outcome.FAILED;
    }

    /**
     * Elimina dal server gli asset delle versioni precedenti. Solo per i media già caricati alla versione
     * corrente: se il nuovo upload è fallito, i vecchi asset restano e il media continua a funzionare.
     *
     * @return numero di file eliminati dal server
     */
    public int cleanupOrphans() {
        List<CleanupEntry> entries = cleanup.entries();
        if (entries.isEmpty()) {
            return 0;
        }
        Set<String> deleted = new HashSet<>();
        int deletedRemotely = 0;
        for (CleanupEntry entry : entries) {
            boolean replaced = state.bySha(entry.sha256()).stream() //
                    .anyMatch(r -> r.version() == Pipeline.VERSION && r.status() == Status.UPLOADED);
            if (entry.storagePath().startsWith(Pipeline.versionPrefix())) {
                // path della versione corrente: è in uso, la voce è solo da scartare
                deleted.add(entry.storagePath());
                continue;
            }
            if (!replaced) {
                continue;
            }
            try {
                remote.delete(remotePath(entry.storagePath()));
                deleted.add(entry.storagePath());
                deletedRemotely++;
            } catch (IOException e) {
                log.event("cleanup", entry.storagePath(), entry.sha256(), e.getMessage());
            }
        }
        try {
            cleanup.removeAll(deleted);
        } catch (IOException e) {
            log.event("cleanup", null, null, "impossibile aggiornare " + Pipeline.CLEANUP_FILE + ": " + e.getMessage());
        }
        if (deletedRemotely > 0) {
            log.info("Asset orfani eliminati dal server: " + deletedRemotely + "/" + entries.size());
        }
        return deletedRemotely;
    }

    /**
     * Elimina gli asset locali della versione corrente dei media già caricati, per liberare spazio. Un asset si
     * elimina solo se il suo media è UPLOADED e nessun path con lo stesso contenuto aspetta ancora di caricare gli
     * asset (un reinvio dopo un cambio di album manda solo il manifest). I manifest restano: servono al riuso
     * per file spostati o duplicati e alla pulizia del server dopo un cambio di versione.
     *
     * @return numero di file eliminati
     */
    public int pruneUploadedAssets() {
        Path versionDir = outputDir.resolve(Pipeline.versionPrefix());
        if (!Files.isDirectory(versionDir)) {
            return 0;
        }
        List<Path> files;
        try (var walk = Files.walk(versionDir)) {
            files = walk.filter(Files::isRegularFile).toList();
        } catch (IOException e) {
            log.event("prune", null, null, "impossibile leggere " + versionDir + ": " + e.getMessage());
            return 0;
        }
        int deleted = 0;
        long bytes = 0;
        for (Path file : files) {
            // asset: v{N}/{tipo}/{sha256}.{estensione}
            String name = file.getFileName().toString();
            int dot = name.lastIndexOf('.');
            String sha256 = dot > 0 ? name.substring(0, dot) : name;
            if (!assetsNoLongerNeeded(sha256)) {
                continue;
            }
            try {
                long size = Files.size(file);
                Files.delete(file);
                deleted++;
                bytes += size;
            } catch (IOException e) {
                log.event("prune", null, sha256, "impossibile eliminare " + file + ": " + e.getMessage());
            }
        }
        if (deleted > 0) {
            log.info(String.format("Asset locali eliminati: %d (%.1f MB)", deleted, bytes / 1024.0 / 1024.0));
        }
        return deleted;
    }

    private boolean assetsNoLongerNeeded(String sha256) {
        List<StateRecord> current = state.bySha(sha256).stream().filter(r -> r.version() == Pipeline.VERSION).toList();
        boolean uploaded = current.stream().anyMatch(r -> r.status() == Status.UPLOADED);
        boolean awaitingAssets = current.stream().anyMatch(r -> r.status().isPendingUpload() && !r.assetsUploaded());
        return uploaded && !awaitingAssets;
    }

    String remotePath(String storagePath) {
        return remoteBaseDir + "/" + storagePath;
    }
}
