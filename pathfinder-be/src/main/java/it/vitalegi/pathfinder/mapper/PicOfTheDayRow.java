package it.vitalegi.pathfinder.mapper;

import java.time.LocalDate;
import java.util.UUID;

/** Riga dello storico di "Pic of the day": il giorno e il suo media. */
public record PicOfTheDayRow(LocalDate day, UUID mediaId) {
}
