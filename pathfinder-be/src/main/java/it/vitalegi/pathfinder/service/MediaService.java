package it.vitalegi.pathfinder.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import it.vitalegi.pathfinder.constant.SortDirection;
import it.vitalegi.pathfinder.dto.MediaAssetDto;
import it.vitalegi.pathfinder.dto.MediaSearchRequestDto;
import it.vitalegi.pathfinder.dto.MediaSummaryDto;
import it.vitalegi.pathfinder.dto.PageResponse;
import it.vitalegi.pathfinder.entity.MediaAssetEntity;
import it.vitalegi.pathfinder.entity.MediaEntity;
import it.vitalegi.pathfinder.mapper.MediaAssetMapper;
import it.vitalegi.pathfinder.mapper.MediaMapper;
import it.vitalegi.pathfinder.model.MediaSearchCriteria;
import it.vitalegi.pathfinder.util.BadCursorException;
import it.vitalegi.pathfinder.util.CursorCodec;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.BadRequestException;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;


@ApplicationScoped
public class MediaService {
    private static final int DEFAULT_PAGE_SIZE = 60;
    private static final int MAX_PAGE_SIZE = 200;

    @Inject
    MediaMapper mediaMapper;

    @Inject
    MediaAssetMapper mediaAssetMapper;

    @Inject
    S3PresignedUrlService s3PresignedUrlService;

    public void deleteMediaById(UUID mediaId) {
        mediaMapper.deleteById(mediaId);
    }

    public PageResponse<MediaSummaryDto> search(MediaSearchRequestDto request) {
        var sortDir = SortDirection.ASC.equalsIgnoreCase(request.sortDir()) ? SortDirection.ASC : SortDirection.DESC;
        var pageSize = normalizePageSize(request.pageSize());

        var cursorTakenAt = (java.time.Instant) null;
        UUID cursorMediaId = null;
        if (request.cursor() != null && !request.cursor().isBlank()) {
            CursorCodec.Cursor decoded = CursorCodec.decode(request.cursor());
            if (!decoded.sortDir().equals(sortDir)) {
                throw new BadCursorException("Cursor isn't compatible with requested sorting direction");
            }
            cursorTakenAt = decoded.takenAt();
            cursorMediaId = decoded.mediaId();
        }

        var tagFilters = toTagFilters(request.tagFilters());

        var criteria = new MediaSearchCriteria( //
                tagFilters, //
                request.type(), //
                request.takenAfter(), //
                request.takenBefore(), //
                request.minWidth(), //
                request.maxWidth(), //
                request.minHeight(), //
                request.maxHeight(), //
                request.minLat(), //
                request.maxLat(), //
                request.minLon(), //
                request.maxLon() //
        );

        var rows = mediaMapper.search(criteria, tagFilters.size(), sortDir, cursorTakenAt, cursorMediaId, pageSize + 1);

        var hasMore = rows.size() > pageSize;
        var pageRows = hasMore ? rows.subList(0, pageSize) : rows;

        var assetsByMediaId = fetchAssets(pageRows);
        var items = pageRows.stream().map(m -> {
                    var assets = assetsByMediaId.get(m.getMediaId());
                    if (assets != null) {
                        return toSummary(m, assets.stream().map(this::toMediaAsset).toList());
                    }
                    return toSummary(m, List.of());
                }) //
                .toList();

        String nextCursor = null;
        if (hasMore && !pageRows.isEmpty()) {
            var last = pageRows.getLast();
            nextCursor = CursorCodec.encode(sortDir, last.getTakenAt(), last.getMediaId());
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

    private Map<UUID, List<MediaAssetEntity>> fetchAssets(List<MediaEntity> pageRows) {
        if (pageRows.isEmpty()) {
            return Map.of();
        }
        List<UUID> mediaIds = pageRows.stream().map(MediaEntity::getMediaId).toList();
        List<MediaAssetEntity> previews = mediaAssetMapper //
                .selectList(Wrappers.lambdaQuery(MediaAssetEntity.class) //
                        .in(MediaAssetEntity::getMediaId, mediaIds) //
                );
        return previews.stream().collect(Collectors.groupingBy(MediaAssetEntity::getMediaId));
    }

    private MediaSummaryDto toSummary(MediaEntity media, List<MediaAssetDto> assets) {
        return new MediaSummaryDto( //
                media.getMediaId(), //
                media.getFilename(), //
                media.getKind(), //
                media.getGpsLatitude(), //
                media.getGpsLongitude(), //
                media.getGpsAltitude(), //
                media.getTakenAt(), //
                media.getWidth(), //
                media.getHeight(), //
                media.getSizeBytes(), //
                media.getDurationMilliseconds(), //
                media.getContentType(), //
                assets);
    }

    private MediaAssetDto toMediaAsset(MediaAssetEntity asset) {
        var previewUrl = s3PresignedUrlService.presign(asset.getStoragePath());

        return new MediaAssetDto( //
                asset.getMediaId(), //
                asset.getMediaAssetId(), //
                asset.getMediaAssetType(), //
                asset.getAssetKind(), //
                asset.getWidth(), //
                asset.getHeight(), //
                asset.getSizeBytes(), //
                asset.getContentType(), //
                asset.getStoragePath(), //
                previewUrl //
        );
    }

    public List<MediaEntity> findByContentType(String contentType) {
        return mediaMapper.selectList( //
                Wrappers.lambdaQuery(MediaEntity.class) //
                        .eq(MediaEntity::getContentType, contentType) //
                        .orderByDesc(MediaEntity::getCreateDate));
    }

    public void save(MediaEntity media) {
        mediaMapper.insert(media);
    }
}
