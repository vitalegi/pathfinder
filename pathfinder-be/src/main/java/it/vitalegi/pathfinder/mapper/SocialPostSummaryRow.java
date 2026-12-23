package it.vitalegi.pathfinder.mapper;

import it.vitalegi.pathfinder.constant.PostStatus;

import java.time.LocalDate;
import java.util.UUID;

/** Post con il numero di media visibili e il primo di essi (copertina), null se non ce ne sono. */
public record SocialPostSummaryRow(UUID postId, String title, PostStatus status, LocalDate publishDate,
                                   Integer mediaCount, UUID coverMediaId) {
}
