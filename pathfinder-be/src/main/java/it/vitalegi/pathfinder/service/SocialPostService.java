package it.vitalegi.pathfinder.service;

import it.vitalegi.pathfinder.constant.PostStatus;
import it.vitalegi.pathfinder.dto.CreateSocialPostRequest;
import it.vitalegi.pathfinder.dto.MediaSummaryDto;
import it.vitalegi.pathfinder.dto.MediaTagValueDto;
import it.vitalegi.pathfinder.dto.SocialPostDto;
import it.vitalegi.pathfinder.dto.SocialPostSummaryDto;
import it.vitalegi.pathfinder.dto.UpdateSocialPostRequest;
import it.vitalegi.pathfinder.mapper.SocialPostMediaRow;
import it.vitalegi.pathfinder.model.Media;
import it.vitalegi.pathfinder.model.SocialPost;
import it.vitalegi.pathfinder.repository.MediaRepository;
import it.vitalegi.pathfinder.repository.SocialPostRepository;
import it.vitalegi.pathfinder.repository.TagRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.NotFoundException;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Post per i social (issue #76): un insieme ordinato di media con titolo, didascalia, data di pubblicazione, stato e
 * tag. I media nel Cestino restano nel post ma non si vedono; al ripristino tornano nella loro posizione. Un media
 * eliminato definitivamente esce dal post (cascata), e un post rimasto vuoto resta.
 */
@ApplicationScoped
public class SocialPostService {

    static final String DEFAULT_TITLE = "Nuovo post";
    static final String ALBUM_NAMESPACE = "Etichetta";
    static final String ALBUM_NAME = "Album";

    @Inject
    SocialPostRepository socialPostRepository;
    @Inject
    MediaRepository mediaRepository;
    @Inject
    TagRepository tagRepository;
    @Inject
    MediaService mediaService;

    public List<SocialPostSummaryDto> list() {
        var rows = socialPostRepository.findSummaries();
        var coverIds = rows.stream().map(r -> r.coverMediaId()).filter(id -> id != null).toList();
        var covers = mediaService.toSummaries(mediaRepository.findVisibleByIds(coverIds)).stream() //
                .collect(Collectors.toMap(MediaSummaryDto::mediaId, Function.identity()));
        return rows.stream().map(r -> new SocialPostSummaryDto(r.postId(), r.title(), r.status(), r.publishDate(), //
                r.mediaCount(), r.coverMediaId() == null ? null : covers.get(r.coverMediaId()))).toList();
    }

    public SocialPostDto get(UUID postId) {
        var post = socialPostRepository.findById(postId).orElseThrow(() -> new NotFoundException("Post not found"));
        var visibleIds = socialPostRepository.findMedia(postId).stream() //
                .filter(r -> !r.deleted()).map(SocialPostMediaRow::mediaId).toList();
        return new SocialPostDto(post.postId(), post.title(), post.caption(), post.publishDate(), post.status(), //
                socialPostRepository.findTags(postId), summaries(visibleIds));
    }

    /** Nuovo post in bozza con i tag comuni ai media; senza titolo prende l'album comune, se c'è. */
    @Transactional
    public SocialPostDto create(CreateSocialPostRequest request) {
        var mediaIds = visible(request.mediaIds());
        if (mediaIds.isEmpty()) {
            throw new BadRequestException("A post needs at least one media");
        }
        var tags = socialPostRepository.findCommonTags(mediaIds);
        var title = isBlank(request.title()) ? defaultTitle(tags) : request.title().strip();
        var postId = UUID.randomUUID();
        socialPostRepository.insert(new SocialPost(postId, title, "", null, PostStatus.DRAFT, null, null));
        socialPostRepository.replaceMedia(postId, mediaIds);
        socialPostRepository.replaceTags(postId, tags);
        return get(postId);
    }

    @Transactional
    public SocialPostDto update(UUID postId, UpdateSocialPostRequest request) {
        var post = socialPostRepository.findById(postId).orElseThrow(() -> new NotFoundException("Post not found"));
        if (isBlank(request.title())) {
            throw new BadRequestException("title is required");
        }
        if (request.status() == null) {
            throw new BadRequestException("status is required");
        }
        socialPostRepository.update(new SocialPost(post.postId(), request.title().strip(), //
                request.caption() == null ? "" : request.caption(), request.publishDate(), request.status(), null, null));
        socialPostRepository.replaceMedia(postId, withTrashedInPlace(socialPostRepository.findMedia(postId), visible(request.mediaIds())));
        socialPostRepository.replaceTags(postId, request.tags() == null ? List.of() : List.copyOf(new LinkedHashSet<>(request.tags())));
        return get(postId);
    }

    /** Aggiunge in fondo i media che il post non ha ancora. */
    @Transactional
    public SocialPostDto addMedia(UUID postId, List<UUID> mediaIds) {
        socialPostRepository.findById(postId).orElseThrow(() -> new NotFoundException("Post not found"));
        var current = socialPostRepository.findMedia(postId).stream().map(SocialPostMediaRow::mediaId).toList();
        var all = new LinkedHashSet<>(current);
        all.addAll(visible(mediaIds));
        socialPostRepository.replaceMedia(postId, List.copyOf(all));
        socialPostRepository.touch(postId);
        return get(postId);
    }

    @Transactional
    public void delete(UUID postId) {
        socialPostRepository.delete(postId);
    }

    /** I media indicati senza doppioni e senza quelli assenti o nel Cestino, nell'ordine ricevuto. */
    private List<UUID> visible(List<UUID> mediaIds) {
        if (mediaIds == null || mediaIds.isEmpty()) {
            return List.of();
        }
        var unique = List.copyOf(new LinkedHashSet<>(mediaIds));
        var existing = mediaRepository.findVisibleByIds(unique).stream().map(Media::mediaId).collect(Collectors.toSet());
        return unique.stream().filter(existing::contains).toList();
    }

    /** Il nuovo ordine dei media visibili, con quelli nel Cestino reinseriti nella posizione che avevano. */
    static List<UUID> withTrashedInPlace(List<SocialPostMediaRow> current, List<UUID> visibleOrder) {
        var result = new ArrayList<>(visibleOrder);
        for (int i = 0; i < current.size(); i++) {
            var row = current.get(i);
            if (row.deleted() && !result.contains(row.mediaId())) {
                result.add(Math.min(i, result.size()), row.mediaId());
            }
        }
        return result;
    }

    private List<MediaSummaryDto> summaries(List<UUID> orderedIds) {
        Map<UUID, MediaSummaryDto> byId = mediaService.toSummaries(mediaRepository.findVisibleByIds(orderedIds)).stream() //
                .collect(Collectors.toMap(MediaSummaryDto::mediaId, Function.identity()));
        return orderedIds.stream().map(byId::get).filter(m -> m != null).toList();
    }

    private String defaultTitle(List<MediaTagValueDto> commonTags) {
        return commonTags.stream() //
                .filter(t -> tagRepository.findById(t.tagId()) //
                        .filter(tag -> ALBUM_NAMESPACE.equals(tag.namespace()) && ALBUM_NAME.equals(tag.name())) //
                        .isPresent()) //
                .map(MediaTagValueDto::value).findFirst().orElse(DEFAULT_TITLE);
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
