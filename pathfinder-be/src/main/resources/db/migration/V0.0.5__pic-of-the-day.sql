-- Media del giorno ("Pic of the day"): uno per giorno (Europe/Rome), scelto a caso alla prima richiesta.
-- Si tengono solo gli ultimi 30 giorni, che servono a non riproporre gli stessi media.
CREATE TABLE pic_of_the_day (
    day DATE PRIMARY KEY,
    media_id UUID NOT NULL REFERENCES media (media_id) ON DELETE CASCADE,
    create_date TIMESTAMPTZ NOT NULL DEFAULT now()
);
