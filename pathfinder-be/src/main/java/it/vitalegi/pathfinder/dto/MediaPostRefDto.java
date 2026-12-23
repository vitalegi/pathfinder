package it.vitalegi.pathfinder.dto;

import it.vitalegi.pathfinder.constant.PostStatus;

import java.time.LocalDate;
import java.util.UUID;

/** Post per i social in cui compare un media (storico nel viewer, avviso "già pubblicato"). */
public record MediaPostRefDto(UUID postId, String title, PostStatus status, LocalDate publishDate) {
}
