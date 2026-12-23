-- Social (issue #76): media segnati come "interessanti", candidati per un post. NULL = non segnato.
ALTER TABLE media ADD COLUMN interesting_at TIMESTAMPTZ;

-- La scheda "Interessanti" e il filtro della galleria leggono pochi media su tutta la tabella
CREATE INDEX media_interesting_idx ON media (interesting_at) WHERE interesting_at IS NOT NULL;
