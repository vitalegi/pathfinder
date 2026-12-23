package it.vitalegi.pathfinder.mapper;

import it.vitalegi.pathfinder.constant.PostStatus;

import java.time.LocalDate;
import java.util.UUID;

/** Post in cui compare un media, per raggrupparli per media. */
public record MediaPostRow(UUID mediaId, UUID postId, String title, PostStatus status, LocalDate publishDate) {
}
