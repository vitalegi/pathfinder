package it.vitalegi.pathfinder.ingestion.process;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/** Esegue i comandi con ProcessBuilder, senza shell: gli argomenti arrivano al programma così come sono. */
public class SystemProcessRunner implements ProcessRunner {

    private final long timeoutMinutes;

    public SystemProcessRunner(long timeoutMinutes) {
        this.timeoutMinutes = timeoutMinutes;
    }

    @Override
    public Result run(List<String> command) {
        Process process;
        try {
            process = new ProcessBuilder(command).start();
        } catch (IOException e) {
            return new Result(-1, "", "impossibile avviare " + command.getFirst() + ": " + e.getMessage());
        }
        // stdout e stderr letti in parallelo, altrimenti un buffer pieno blocca il processo
        CompletableFuture<String> stdout = CompletableFuture.supplyAsync(() -> read(process.getInputStream()));
        CompletableFuture<String> stderr = CompletableFuture.supplyAsync(() -> read(process.getErrorStream()));
        try {
            process.getOutputStream().close();
            if (!process.waitFor(timeoutMinutes, TimeUnit.MINUTES)) {
                process.destroyForcibly();
                return new Result(-1, stdout.getNow(""), "timeout dopo " + timeoutMinutes + " minuti: " + command.getFirst());
            }
            return new Result(process.exitValue(), stdout.join(), stderr.join());
        } catch (InterruptedException e) {
            process.destroyForcibly();
            Thread.currentThread().interrupt();
            return new Result(-1, "", "interrotto");
        } catch (IOException e) {
            return new Result(-1, "", e.getMessage());
        }
    }

    private static String read(InputStream in) {
        try (in) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return "";
        }
    }
}
