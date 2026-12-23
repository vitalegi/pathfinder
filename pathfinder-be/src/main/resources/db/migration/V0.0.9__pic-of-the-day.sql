-- "Pic of the day" (issue #70): un solo media al giorno con lo storico di un anno, al posto dei 12 di
-- "Pics of the day". Lo storico precedente si elimina: si riparte dal primo giorno in cui la sezione viene aperta.
DROP TABLE pics_of_the_day;

CREATE TABLE pic_of_the_day (
    day DATE PRIMARY KEY,
    media_id UUID NOT NULL REFERENCES media (media_id) ON DELETE CASCADE,
    create_date TIMESTAMPTZ NOT NULL DEFAULT now()
);
