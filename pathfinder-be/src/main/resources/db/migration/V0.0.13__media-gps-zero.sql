-- GPS 0/0: alcune fotocamere (es. Pixel) lo scrivono quando non hanno il segnale. Non è una posizione vera: i media
-- salvati così restano senza posizione, tranne quelli con la posizione messa a mano dall'app (gps_edited).
UPDATE media
SET gps_latitude = NULL, gps_longitude = NULL, gps_altitude = NULL, last_updated = now()
WHERE gps_latitude = 0 AND gps_longitude = 0 AND NOT gps_edited;
