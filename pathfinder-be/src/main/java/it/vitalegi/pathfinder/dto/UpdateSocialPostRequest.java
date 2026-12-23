package it.vitalegi.pathfinder.dto;

import it.vitalegi.pathfinder.constant.PostStatus;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Sostituisce titolo, didascalia, data, stato, tag e ordine dei media. I media del post nel Cestino, che il frontend
 * non vede, restano nella loro posizione.
 */
public record UpdateSocialPostRequest(String title, String caption, LocalDate publishDate, PostStatus status,
                                      List<MediaTagValueDto> tags, List<UUID> mediaIds) {
}
