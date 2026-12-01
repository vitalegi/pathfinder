package it.vitalegi.pathfinder.ingestion.media;

/** Larghezza e altezza come le vede l'utente (rotazione già applicata). */
public record Dimensions(int width, int height) {

    public Dimensions swapped() {
        return new Dimensions(height, width);
    }

    public boolean isPortrait() {
        return height > width;
    }

    /** Dimensioni orientate come {@code reference} (verticale/orizzontale), mantenendo i valori. */
    public Dimensions orientedLike(Dimensions reference) {
        if (reference == null || width == height || reference.width == reference.height) {
            return this;
        }
        return isPortrait() == reference.isPortrait() ? this : swapped();
    }
}
