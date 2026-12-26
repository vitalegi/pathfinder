package it.vitalegi.pathfinder.service;

import it.vitalegi.pathfinder.constant.SortDirection;
import it.vitalegi.pathfinder.dto.MediaAssetDto;
import it.vitalegi.pathfinder.dto.MediaSearchRequestDto;
import it.vitalegi.pathfinder.dto.MediaSummaryDto;
import it.vitalegi.pathfinder.dto.MediaTagValueDto;
import it.vitalegi.pathfinder.dto.PageResponse;
import it.vitalegi.pathfinder.model.Media;
import it.vitalegi.pathfinder.model.MediaSearchCriteria;
import it.vitalegi.pathfinder.repository.MediaAssetRepository;
import it.vitalegi.pathfinder.repository.MediaRepository;
import it.vitalegi.pathfinder.repository.MediaTagValueRepository;
import it.vitalegi.pathfinder.repository.SocialPostRepository;
import it.vitalegi.pathfinder.dto.MediaPostRefDto;
import it.vitalegi.pathfinder.util.BadCursorException;
import it.vitalegi.pathfinder.util.CursorCodec;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.BadRequestException;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;


@ApplicationScoped
public class MediaService {

    private static final int DEFAULT_PAGE_SIZE = 60;
    private static final int MAX_PAGE_SIZE = 200;

    @Inject
    MediaRepository mediaRepository;
    @Inject
    MediaAssetRepository mediaAssetRepository;
    @Inject
    MediaTagValueRepository mediaTagValueRepository;
    @Inject
    SocialPostRepository socialPostRepository;
    @Inject
    SecureLinkService secureLinkService;


    public void deleteMediaById(UUID mediaId) {
        mediaRepository.deleteById(mediaId);
    }

    public PageResponse<MediaSummaryDto> search(MediaSearchRequestDto request) {
        var sortDir = SortDirection.ASC.equalsIgnoreCase(request.sortDir()) ? SortDirection.ASC : SortDirection.DESC;
        var pageSize = normalizePageSize(request.pageSize());

        Instant cursorTakenAt = null;
        UUID cursorMediaId = null;
        if (request.cursor() != null && !request.cursor().isBlank()) {
            CursorCodec.Cursor decoded = CursorCodec.decode(request.cursor());
            if (!decoded.sortDir().equals(sortDir)) {
                throw new BadCursorException("Cursor isn't compatible with requested sorting direction");
            }
            cursorTakenAt = decoded.takenAt();
            cursorMediaId = decoded.mediaId();
        }

        validateTakenDay(request.takenMonth(), request.takenDay());
        var criteria = new MediaSearchCriteria( //
                toTagFilters(request.tagFilters()), //
                request.kinds(), //
                request.takenAfter(), //
                request.takenBefore(), //
                request.minWidth(), //
                request.maxWidth(), //
                request.minHeight(), //
                request.maxHeight(), //
                request.minLat(), //
                request.maxLat(), //
                request.minLon(), //
                request.maxLon(), //
                request.takenMonth(), //
                request.takenDay(), //
                request.interesting(), //
                request.post(), //
                SortDirection.ASC.equals(sortDir), //
                cursorTakenAt, //
                cursorMediaId, //
                pageSize + 1, //
                null);
        var rows = mediaRepository.search(criteria);

        var hasMore = rows.size() > pageSize;
        List<Media> pageRows = hasMore ? rows.subList(0, pageSize) : rows;
        var items = toSummaries(pageRows);

        String nextCursor = null;
        if (hasMore && !pageRows.isEmpty()) {
            var last = pageRows.getLast();
            nextCursor = CursorCodec.encode(sortDir, last.takenAt(), last.mediaId());
        }

        return new PageResponse<>(items, nextCursor);
    }

    /** Un media a caso fuori dal Cestino ("Mi sento fortunato"), vuoto se non ce ne sono. */
    public Optional<MediaSummaryDto> random() {
        return random(UUID.randomUUID());
    }

    /** Il media che segue il punto dato nell'ordine degli id: con un punto casuale, un media a caso. */
    Optional<MediaSummaryDto> random(UUID from) {
        return mediaRepository.findFirstFromWrapping(from).map(this::toSummary);
    }

    /** Il media con l'id dato, vuoto se non esiste o è nel Cestino. */
    public Optional<MediaSummaryDto> summary(UUID mediaId) {
        return mediaRepository.findById(mediaId).filter(media -> media.deletedAt() == null).map(this::toSummary);
    }

    private MediaSummaryDto toSummary(Media media) {
        return toSummaries(List.of(media)).getFirst();
    }

    /** Media con asset (URL firmati) e tag, nello stesso ordine della lista ricevuta. */
    public List<MediaSummaryDto> toSummaries(List<Media> media) {
        var mediaIds = media.stream().map(Media::mediaId).toList();
        var assetsByMediaId = mediaAssetRepository.findByMediaIds(mediaIds).stream() //
                .map(this::withSecureLink) //
                .collect(Collectors.groupingBy(MediaAssetDto::mediaId));
        var tagsByMediaId = mediaTagValueRepository.findValuesByMediaIds(mediaIds);
        var postsByMediaId = socialPostRepository.findPostsByMediaIds(mediaIds);
        return media.stream().map(m -> toSummary(m, //
                assetsByMediaId.getOrDefault(m.mediaId(), List.of()), //
                tagsByMediaId.getOrDefault(m.mediaId(), List.of()), //
                postsByMediaId.getOrDefault(m.mediaId(), List.of()))).toList();
    }

    private void validateTakenDay(Integer month, Integer day) {
        if (month == null && day == null) {
            return;
        }
        if (month == null || day == null) {
            throw new BadRequestException("takenMonth and takenDay must be set together");
        }
        if (month < 1 || month > 12 || day < 1 || day > 31) {
            throw new BadRequestException("takenMonth must be 1-12 and takenDay 1-31");
        }
    }

    List<MediaSearchCriteria.TagFilter> toTagFilters(List<MediaSearchRequestDto.TagFilterDto> dtos) {
        if (dtos == null) {
            return List.of();
        }
        List<MediaSearchCriteria.TagFilter> result = new ArrayList<>();
        for (var dto : dtos) {
            if (dto.values() == null || dto.values().isEmpty()) {
                throw new BadRequestException("tagFilters with tagId " + dto.tagId() + " with no values");
            }
            result.add(new MediaSearchCriteria.TagFilter(dto.tagId(), dto.values()));
        }
        return result;
    }

    private int normalizePageSize(Integer requested) {
        if (requested == null) {
            return DEFAULT_PAGE_SIZE;
        }
        return Math.min(Math.max(requested, 1), MAX_PAGE_SIZE);
    }

    private MediaSummaryDto toSummary(Media m, List<MediaAssetDto> assets, List<MediaTagValueDto> tags,
                                      List<MediaPostRefDto> posts) {
        return new MediaSummaryDto( //
                m.mediaId(), //
                m.filename(), //
                m.kind(), //
                m.gpsLatitude(), //
                m.gpsLongitude(), //
                m.gpsAltitude(), //
                m.takenAt(), //
                m.width(), //
                m.height(), //
                m.sizeBytes(), //
                m.durationMilliseconds(), //
                m.contentType(), //
                assets, //
                tags, //
                m.deletedAt(), //
                m.interestingAt() != null, //
                posts);
    }

    private MediaAssetDto withSecureLink(MediaAssetDto a) {
        var presignedUrl = secureLinkService.buildSecureLink(a.storagePath());
        return new MediaAssetDto(a.mediaId(), a.mediaAssetId(), a.mediaAssetType(), a.assetKind(), a.width(), a.height(), //
                a.sizeBytes(), a.contentType(), a.storagePath(), presignedUrl);
    }
}
