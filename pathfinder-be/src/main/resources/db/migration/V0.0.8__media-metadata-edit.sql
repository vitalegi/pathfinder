-- Modifica dei metadati dall'app (issue #60): i campi modificati a mano vincono su una nuova ingestion.
ALTER TABLE media ADD COLUMN taken_at_edited BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE media ADD COLUMN gps_edited BOOLEAN NOT NULL DEFAULT FALSE;

-- Valori automatici tolti a mano: l'ingestion non li rimette.
CREATE TABLE media_tag_value_removed (
    media_id UUID NOT NULL REFERENCES media (media_id) ON DELETE CASCADE,
    tag_id   UUID NOT NULL REFERENCES tag (tag_id) ON DELETE CASCADE,
    value    TEXT NOT NULL,
    PRIMARY KEY (media_id, tag_id, value)
);
