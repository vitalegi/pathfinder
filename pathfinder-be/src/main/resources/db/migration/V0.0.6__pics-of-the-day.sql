-- "Pics of the day": 12 media per giorno invece di uno, nell'ordine in cui sono stati scelti (position).
-- Lo storico tiene gli ultimi 30 giorni, che servono a non riproporre gli stessi media.
ALTER TABLE pic_of_the_day RENAME TO pics_of_the_day;
ALTER TABLE pics_of_the_day DROP CONSTRAINT pic_of_the_day_pkey;
ALTER TABLE pics_of_the_day ADD COLUMN position SMALLINT NOT NULL DEFAULT 0;
ALTER TABLE pics_of_the_day ADD CONSTRAINT pics_of_the_day_pkey PRIMARY KEY (day, media_id);
