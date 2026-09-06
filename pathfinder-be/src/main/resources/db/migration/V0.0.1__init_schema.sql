CREATE TABLE media (
    media_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    filename TEXT NOT NULL,
    type VARCHAR(10) NOT NULL CHECK (type IN ('IMAGE', 'VIDEO')),
    gps_latitude DOUBLE PRECISION,
    gps_longitude DOUBLE PRECISION,
    gps_altitude DOUBLE PRECISION,
    width INTEGER,
    height INTEGER,
    size_bytes BIGINT NOT NULL,
    duration_milliseconds INTEGER,
    content_type VARCHAR(100) NOT NULL,
    taken_at TIMESTAMPTZ NOT NULL,
    create_date TIMESTAMPTZ NOT NULL DEFAULT now(),
    last_updated TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_media_create_date ON media (create_date DESC, media_id DESC);
CREATE INDEX idx_media_taken_at ON media (taken_at DESC, media_id DESC);
CREATE INDEX idx_media_filename ON media (filename, media_id);

CREATE TABLE media_asset (
    media_asset_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    media_asset_type VARCHAR(20) NOT NULL CHECK (media_asset_type IN ('THUMB_SMALL', 'THUMB_LARGE', 'PREVIEW', 'ORIGINAL')),
    type VARCHAR(10) NOT NULL CHECK (type IN ('IMAGE', 'VIDEO')),
    media_id UUID NOT NULL REFERENCES media (media_id) ON DELETE CASCADE,
    width INTEGER,
    height INTEGER,
    size_bytes BIGINT NOT NULL,
    content_type VARCHAR(100) NOT NULL,
    storage_path TEXT NOT NULL,

    CONSTRAINT uq_media_asset_media_type UNIQUE (media_id, media_asset_type)
);

CREATE TABLE tag (
    tag_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    source VARCHAR(10) NOT NULL CHECK (source IN ('EXIF', 'FS', 'USER')),
    namespace VARCHAR(200) NOT NULL,
    name VARCHAR(500) NOT NULL,

    CONSTRAINT uq_tag_source_namespace_name UNIQUE (source, namespace, name)
);

CREATE INDEX idx_tag_namespace_name ON tag (namespace, name);

CREATE TABLE media_tag_value (
    media_tag_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    media_id UUID NOT NULL REFERENCES media (media_id) ON DELETE CASCADE,
    type VARCHAR(20) NOT NULL CHECK (type IN ('AUTO', 'USER_INPUT')),
    tag_id UUID NOT NULL REFERENCES tag (tag_id) ON DELETE CASCADE,
    value TEXT NOT NULL,

    CONSTRAINT uq_media_tag_value UNIQUE (media_id, tag_id, value)
);

CREATE INDEX idx_media_tag_value_media_id ON media_tag_value (media_id);
CREATE INDEX idx_media_tag_value_tag_value ON media_tag_value (tag_id, value);
