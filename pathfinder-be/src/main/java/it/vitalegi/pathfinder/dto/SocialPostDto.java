package it.vitalegi.pathfinder.dto;

import it.vitalegi.pathfinder.constant.PostStatus;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Dettaglio di un post: i media sono in ordine, senza quelli nel Cestino. */
public record SocialPostDto(UUID postId, String title, String caption, LocalDate publishDate, PostStatus status,
                            List<MediaTagValueDto> tags, List<MediaSummaryDto> media) {
}
