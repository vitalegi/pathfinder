package it.vitalegi.pathfinder.dto;

import java.util.List;
import java.util.UUID;

/** Nuovo post con i media indicati, in quest'ordine; senza titolo prende l'album comune ai media. */
public record CreateSocialPostRequest(String title, List<UUID> mediaIds) {
}
