package it.vitalegi.pathfinder.ingestion.process;

import java.util.List;

/** Esecuzione di un comando esterno (exiftool, ffmpeg, ffprobe, magick); interfaccia per poterla simulare nei test. */
public interface ProcessRunner {

    Result run(List<String> command);

    record Result(int exitCode, String stdout, String stderr) {
        public boolean ok() {
            return exitCode == 0;
        }
    }
}
