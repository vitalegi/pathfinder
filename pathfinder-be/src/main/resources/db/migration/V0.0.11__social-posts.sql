-- Social (issue #76): post da pubblicare, insiemi ordinati di media con titolo, didascalia, data e stato.
CREATE TABLE social_post (
    post_id      UUID PRIMARY KEY,
    title        VARCHAR(200) NOT NULL,
    caption      TEXT         NOT NULL DEFAULT '',
    publish_date DATE,
    status       VARCHAR(20)  NOT NULL CHECK (status IN ('DRAFT', 'READY', 'PUBLISHED')),
    create_date  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    last_updated TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- Media del post in ordine. Un media nel Cestino resta (nascosto); eliminato definitivamente esce dal post.
CREATE TABLE social_post_media (
    post_id  UUID    NOT NULL REFERENCES social_post (post_id) ON DELETE CASCADE,
    media_id UUID    NOT NULL REFERENCES media (media_id) ON DELETE CASCADE,
    position INTEGER NOT NULL,
    PRIMARY KEY (post_id, media_id)
);
CREATE INDEX social_post_media_media_idx ON social_post_media (media_id);

-- Tag del post (di solito l'album), per ritrovare altri media dello stesso gruppo
CREATE TABLE social_post_tag (
    post_id UUID NOT NULL REFERENCES social_post (post_id) ON DELETE CASCADE,
    tag_id  UUID NOT NULL REFERENCES tag (tag_id) ON DELETE CASCADE,
    value   TEXT NOT NULL,
    PRIMARY KEY (post_id, tag_id, value)
);
