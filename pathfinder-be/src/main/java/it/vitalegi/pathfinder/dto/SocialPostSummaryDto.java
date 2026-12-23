package it.vitalegi.pathfinder.dto;

import it.vitalegi.pathfinder.constant.PostStatus;

import java.time.LocalDate;
import java.util.UUID;

/** Post nell'elenco: copertina (primo media visibile, null se il post è vuoto) e numero di media visibili. */
public record SocialPostSummaryDto(UUID postId, String title, PostStatus status, LocalDate publishDate,
                                   int mediaCount, MediaSummaryDto cover) {
}
