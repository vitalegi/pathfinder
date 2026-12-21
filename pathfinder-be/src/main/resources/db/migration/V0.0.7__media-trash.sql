-- Cestino (issue #59): un media eliminato resta in tabella con deleted_at valorizzato e sparisce da galleria,
-- "Accadde oggi", "Pics of the day", tag e download. Dopo 30 giorni (o a richiesta) si elimina definitivamente.
ALTER TABLE media ADD COLUMN deleted_at TIMESTAMPTZ;
CREATE INDEX media_deleted_at_idx ON media (deleted_at DESC, media_id DESC) WHERE deleted_at IS NOT NULL;

-- Contenuti eliminati definitivamente: se l'ingestion li ritrova (stesso sha256) non tornano in galleria.
CREATE TABLE purged_media (
    sha256    VARCHAR(64) PRIMARY KEY,
    purged_at TIMESTAMPTZ NOT NULL
);
