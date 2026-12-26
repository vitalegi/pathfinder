-- Mappa dei media (issue #67): ricerca per area visibile
CREATE INDEX media_gps_idx ON media (gps_latitude, gps_longitude)
    WHERE deleted_at IS NULL AND gps_latitude IS NOT NULL AND gps_longitude IS NOT NULL;
