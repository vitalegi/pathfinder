package it.vitalegi.pathfinder.service;

import it.vitalegi.pathfinder.constant.SortDirection;
import it.vitalegi.pathfinder.dto.MediaAssetDto;
import it.vitalegi.pathfinder.dto.MediaSearchRequestDto;
import it.vitalegi.pathfinder.dto.MediaSummaryDto;
import it.vitalegi.pathfinder.dto.PageResponse;
import it.vitalegi.pathfinder.model.MediaSearchCriteria;
import it.vitalegi.pathfinder.repository.MediaRepository;
import it.vitalegi.pathfinder.util.BadCursorException;
import it.vitalegi.pathfinder.util.CursorCodec;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.BadRequestException;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.jooq.SortField;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import static it.vitalegi.pathfinder.generated.jooq.Tables.MEDIA;
import static it.vitalegi.pathfinder.generated.jooq.Tables.MEDIA_ASSET;
import static it.vitalegi.pathfinder.generated.jooq.Tables.MEDIA_TAG_VALUE;
import static org.jooq.impl.DSL.countDistinct;
import static org.jooq.impl.DSL.row;

@ApplicationScoped
public class MediaService {

    private static final int DEFAULT_PAGE_SIZE = 60;
    private static final int MAX_PAGE_SIZE = 200;

    @Inject
    DSLContext dsl;
    @Inject
    MediaRepository mediaRepository;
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

        var tagFilters = toTagFilters(request.tagFilters());
        var conditions = buildConditions(request, tagFilters, sortDir, cursorTakenAt, cursorMediaId);

        List<SortField<?>> sortFields = SortDirection.ASC.equals(sortDir)
                ? List.of(MEDIA.TAKEN_AT.asc(), MEDIA.MEDIA_ID.asc())
                : List.of(MEDIA.TAKEN_AT.desc(), MEDIA.MEDIA_ID.desc());

        var rows = dsl.select(MEDIA.fields())
                .from(MEDIA)
                .where(conditions)
                .orderBy(sortFields)
                .limit(pageSize + 1)
                .fetch();

        var hasMore = rows.size() > pageSize;
        List<Record> pageRows = hasMore ? rows.subList(0, pageSize) : rows;

        var assetsByMediaId = fetchAssets(pageRows);
        var items = pageRows.stream()
                .map(m -> toSummary(m, assetsByMediaId.getOrDefault(m.get(MEDIA.MEDIA_ID), List.of())))
                .toList();

        String nextCursor = null;
        if (hasMore && !pageRows.isEmpty()) {
            var last = pageRows.getLast();
            nextCursor = CursorCodec.encode(sortDir, last.get(MEDIA.TAKEN_AT), last.get(MEDIA.MEDIA_ID));
        }

        return new PageResponse<>(items, nextCursor);
    }

    private List<Condition> buildConditions(MediaSearchRequestDto request,
                                            List<MediaSearchCriteria.TagFilter> tagFilters,
                                            String sortDir,
                                            Instant cursorTakenAt,
                                            UUID cursorMediaId) {
        var conditions = new ArrayList<Condition>();

        if (!tagFilters.isEmpty()) {
            var tagConditions = tagFilters.stream()
                    .map(tf -> MEDIA_TAG_VALUE.TAG_ID.eq(tf.tagId()).and(MEDIA_TAG_VALUE.VALUE.in(tf.values())))
                    .reduce(Condition::or)
                    .orElseThrow();

            var matchingMediaIds = dsl.select(MEDIA_TAG_VALUE.MEDIA_ID)
                    .from(MEDIA_TAG_VALUE)
                    .where(tagConditions)
                    .groupBy(MEDIA_TAG_VALUE.MEDIA_ID)
                    .having(countDistinct(MEDIA_TAG_VALUE.TAG_ID).eq(tagFilters.size()));

            conditions.add(MEDIA.MEDIA_ID.in(matchingMediaIds));
        }

        if (request.type() != null) {
            conditions.add(MEDIA.KIND.eq(request.type()));
        }
        if (request.takenAfter() != null) {
            conditions.add(MEDIA.TAKEN_AT.ge(request.takenAfter()));
        }
        if (request.takenBefore() != null) {
            conditions.add(MEDIA.TAKEN_AT.le(request.takenBefore()));
        }
        if (request.minWidth() != null) {
            conditions.add(MEDIA.WIDTH.ge(request.minWidth()));
        }
        if (request.maxWidth() != null) {
            conditions.add(MEDIA.WIDTH.le(request.maxWidth()));
        }
        if (request.minHeight() != null) {
            conditions.add(MEDIA.HEIGHT.ge(request.minHeight()));
        }
        if (request.maxHeight() != null) {
            conditions.add(MEDIA.HEIGHT.le(request.maxHeight()));
        }
        if (request.minLat() != null) {
            conditions.add(MEDIA.GPS_LATITUDE.ge(request.minLat()));
        }
        if (request.maxLat() != null) {
            conditions.add(MEDIA.GPS_LATITUDE.le(request.maxLat()));
        }
        if (request.minLon() != null) {
            conditions.add(MEDIA.GPS_LONGITUDE.ge(request.minLon()));
        }
        if (request.maxLon() != null) {
            conditions.add(MEDIA.GPS_LONGITUDE.le(request.maxLon()));
        }
        if (cursorTakenAt != null && cursorMediaId != null) {
            var cursorField = row(MEDIA.TAKEN_AT, MEDIA.MEDIA_ID);
            var cursorValue = row(cursorTakenAt, cursorMediaId);
            conditions.add(SortDirection.ASC.equals(sortDir) ? cursorField.gt(cursorValue) : cursorField.lt(cursorValue));
        }

        return conditions;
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

    private Map<UUID, List<MediaAssetDto>> fetchAssets(List<Record> pageRows) {
        if (pageRows.isEmpty()) {
            return Map.of();
        }
        var mediaIds = pageRows.stream().map(r -> r.get(MEDIA.MEDIA_ID)).toList();

        return dsl.select(MEDIA_ASSET.fields())
                .from(MEDIA_ASSET)
                .where(MEDIA_ASSET.MEDIA_ID.in(mediaIds))
                .fetch()
                .stream()
                .map(this::toMediaAsset)
                .collect(Collectors.groupingBy(MediaAssetDto::mediaId));
    }

    private MediaSummaryDto toSummary(Record m, List<MediaAssetDto> assets) {
        return new MediaSummaryDto( //
                m.get(MEDIA.MEDIA_ID), //
                m.get(MEDIA.FILENAME), //
                m.get(MEDIA.KIND), //
                m.get(MEDIA.GPS_LATITUDE), //
                m.get(MEDIA.GPS_LONGITUDE), //
                m.get(MEDIA.GPS_ALTITUDE), //
                m.get(MEDIA.TAKEN_AT), //
                m.get(MEDIA.WIDTH), //
                m.get(MEDIA.HEIGHT), //
                m.get(MEDIA.SIZE_BYTES), //
                m.get(MEDIA.DURATION_MILLISECONDS), //
                m.get(MEDIA.CONTENT_TYPE), //
                assets);
    }

    private MediaAssetDto toMediaAsset(Record r) {
        var presignedUrl = secureLinkService.buildSecureLink(r.get(MEDIA_ASSET.STORAGE_PATH), Duration.ofDays(365));

        return new MediaAssetDto( //
                r.get(MEDIA_ASSET.MEDIA_ID), //
                r.get(MEDIA_ASSET.MEDIA_ASSET_ID), //
                r.get(MEDIA_ASSET.MEDIA_ASSET_TYPE), //
                r.get(MEDIA_ASSET.ASSET_KIND), //
                r.get(MEDIA_ASSET.WIDTH), //
                r.get(MEDIA_ASSET.HEIGHT), //
                r.get(MEDIA_ASSET.SIZE_BYTES), //
                r.get(MEDIA_ASSET.CONTENT_TYPE), //
                r.get(MEDIA_ASSET.STORAGE_PATH), //
                presignedUrl //
        );
    }
}