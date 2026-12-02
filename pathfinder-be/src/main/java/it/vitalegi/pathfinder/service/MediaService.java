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
import it.vitalegi.pathfinder.util.BadCursorException;
import it.vitalegi.pathfinder.util.CursorCodec;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.BadRequestException;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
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
                SortDirection.ASC.equals(sortDir), //
                cursorTakenAt, //
                cursorMediaId, //
                pageSize + 1);
        var rows = mediaRepository.search(criteria);

        var hasMore = rows.size() > pageSize;
        List<Media> pageRows = hasMore ? rows.subList(0, pageSize) : rows;
        var mediaIds = pageRows.stream().map(Media::mediaId).toList();

        var assetsByMediaId = mediaAssetRepository.findByMediaIds(mediaIds).stream() //
                .map(this::withSecureLink) //
                .collect(Collectors.groupingBy(MediaAssetDto::mediaId));
        var tagsByMediaId = mediaTagValueRepository.findValuesByMediaIds(mediaIds);
        var items = pageRows.stream().map(m -> toSummary(m, //
                assetsByMediaId.getOrDefault(m.mediaId(), List.of()), //
                tagsByMediaId.getOrDefault(m.mediaId(), List.of()))).toList();

        String nextCursor = null;
        if (hasMore && !pageRows.isEmpty()) {
            var last = pageRows.getLast();
            nextCursor = CursorCodec.encode(sortDir, last.takenAt(), last.mediaId());
        }

        return new PageResponse<>(items, nextCursor);
    }

    private List<MediaSearchCriteria.TagFilter> toTagFilters(List<MediaSearchRequestDto.TagFilterDto> dtos) {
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

    private MediaSummaryDto toSummary(Media m, List<MediaAssetDto> assets, List<MediaTagValueDto> tags) {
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
                tags);
    }

    private MediaAssetDto withSecureLink(MediaAssetDto a) {
        var presignedUrl = secureLinkService.buildSecureLink(a.storagePath(), Duration.ofDays(365));
        return new MediaAssetDto(a.mediaId(), a.mediaAssetId(), a.mediaAssetType(), a.assetKind(), a.width(), a.height(), //
                a.sizeBytes(), a.contentType(), a.storagePath(), presignedUrl);
    }
}
