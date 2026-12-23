package it.vitalegi.pathfinder.model;

import it.vitalegi.pathfinder.constant.PostStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Riga di {@code social_post}. */
public record SocialPost(UUID postId, String title, String caption, LocalDate publishDate, PostStatus status,
                         Instant createDate, Instant lastUpdated) {
}
