package it.vitalegi.pathfinder.dto;

import java.time.LocalDate;

/** Media del giorno {@code day} (Europe/Rome). */
public record PicOfTheDayDto(LocalDate day, MediaSummaryDto media) {
}
