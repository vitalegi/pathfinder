package it.vitalegi.pathfinder.ingestion.testutil;

import it.vitalegi.pathfinder.ingestion.process.ProcessRunner;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** Registra i comandi e risponde con la funzione configurata. */
public class RecordingProcessRunner implements ProcessRunner {

    public final List<List<String>> commands = new ArrayList<>();
    private final Function<List<String>, Result> handler;

    public RecordingProcessRunner(Function<List<String>, Result> handler) {
        this.handler = handler;
    }

    @Override
    public Result run(List<String> command) {
        commands.add(List.copyOf(command));
        return handler.apply(command);
    }
}
