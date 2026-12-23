package it.vitalegi.pathfinder.repository;

import it.vitalegi.pathfinder.dto.MediaPostRefDto;
import it.vitalegi.pathfinder.dto.MediaTagValueDto;
import it.vitalegi.pathfinder.mapper.SocialPostMapper;
import it.vitalegi.pathfinder.mapper.SocialPostMediaRow;
import it.vitalegi.pathfinder.mapper.SocialPostSummaryRow;
import it.vitalegi.pathfinder.model.SocialPost;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@ApplicationScoped
public class SocialPostRepository {

    @Inject
    SocialPostMapper mapper;

    public void insert(SocialPost post) {
        mapper.insert(post);
    }

    public void update(SocialPost post) {
        mapper.update(post);
    }

    public void touch(UUID postId) {
        mapper.touch(postId);
    }

    public void delete(UUID postId) {
        mapper.delete(postId);
    }

    public void deleteAll() {
        mapper.deleteAll();
    }

    public Optional<SocialPost> findById(UUID postId) {
        return Optional.ofNullable(mapper.findById(postId));
    }

    public List<SocialPostSummaryRow> findSummaries() {
        return mapper.findSummaries();
    }

    public List<SocialPostMediaRow> findMedia(UUID postId) {
        return mapper.findMedia(postId);
    }

    /** Sostituisce i media del post con quelli indicati, in quest'ordine. */
    public void replaceMedia(UUID postId, List<UUID> mediaIds) {
        mapper.deleteMedia(postId);
        if (!mediaIds.isEmpty()) {
            mapper.insertMedia(postId, mediaIds);
        }
    }

    public List<MediaTagValueDto> findTags(UUID postId) {
        return mapper.findTags(postId);
    }

    public void replaceTags(UUID postId, List<MediaTagValueDto> tags) {
        mapper.deleteTags(postId);
        if (!tags.isEmpty()) {
            mapper.insertTags(postId, tags);
        }
    }

    public List<MediaTagValueDto> findCommonTags(List<UUID> mediaIds) {
        return mediaIds.isEmpty() ? List.of() : mapper.findCommonTags(mediaIds);
    }

    /** Post in cui compare ciascun media, dal più recente; i media senza post non hanno una voce. */
    public Map<UUID, List<MediaPostRefDto>> findPostsByMediaIds(List<UUID> mediaIds) {
        if (mediaIds.isEmpty()) {
            return Map.of();
        }
        return mapper.findPostsByMediaIds(mediaIds).stream().collect(Collectors.groupingBy( //
                r -> r.mediaId(), //
                Collectors.mapping(r -> new MediaPostRefDto(r.postId(), r.title(), r.status(), r.publishDate()), Collectors.toList())));
    }
}
