package it.vitalegi.pathfinder.ingestion.media;

/** Esito della generazione di un asset. */
public record ToolOutcome(boolean ok, String error) {

    public static ToolOutcome success() {
        return new ToolOutcome(true, null);
    }

    public static ToolOutcome failure(String error) {
        return new ToolOutcome(false, error);
    }
}
