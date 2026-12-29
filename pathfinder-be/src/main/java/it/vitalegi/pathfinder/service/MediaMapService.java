package it.vitalegi.pathfinder.service;

import it.vitalegi.pathfinder.dto.MediaClusterDto;
import it.vitalegi.pathfinder.dto.MediaMapRequestDto;
import it.vitalegi.pathfinder.dto.MediaSummaryDto;
import it.vitalegi.pathfinder.mapper.MediaMapCellRow;
import it.vitalegi.pathfinder.model.MediaSearchCriteria;
import it.vitalegi.pathfinder.repository.MediaRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.BadRequestException;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Mappa dei media (issue #67). I media con posizione dell'area visibile, con i filtri della galleria, si raggruppano
 * in una griglia quadrata sulla proiezione di Mercatore, con celle di circa {@link #CELL_PX} pixel allo zoom
 * richiesto. Se le celle sono più di {@link #MAX_CLUSTERS}, si uniscono a quattro a quattro (celle grandi il doppio)
 * finché non bastano: nessun media resta fuori. Poi i gruppi con i centri a meno di {@link #MIN_DISTANCE_PX} pixel
 * si uniscono, così due celle confinanti non danno due segnaposto sovrapposti. Il centro di un gruppo è la media
 * delle coordinate dei suoi media;
 * la copertina (il media più recente) c'è solo per i gruppi con al massimo {@link #COVER_MAX_MEDIA} media.
 */
@ApplicationScoped
public class MediaMapService {

    public static final int MAX_CLUSTERS = 50;
    public static final int COVER_MAX_MEDIA = 50;
    /** Distanza minima in pixel tra i centri di due gruppi: i segnaposto più grandi sono larghi 64 pixel */
    public static final int MIN_DISTANCE_PX = 72;
    static final int CELL_PX = 64;
    /** Lato di una tile di MapLibre: allo zoom z il mondo è largo TILE_PX * 2^z pixel */
    static final int TILE_PX = 512;
    static final int MAX_ZOOM = 22;

    @Inject
    MediaRepository mediaRepository;
    @Inject
    MediaService mediaService;

    public List<MediaClusterDto> clusters(MediaMapRequestDto request) {
        validate(request);
        var criteria = new MediaSearchCriteria( //
                mediaService.toTagFilters(request.tagFilters()), //
                request.kinds(), //
                request.takenAfter(), //
                request.takenBefore(), //
                null, null, null, null, //
                request.minLat(), //
                request.maxLat(), //
                request.minLon(), //
                request.maxLon(), //
                null, null, //
                request.interesting(), //
                request.post(), //
                false, null, null, 0, //
                cellSize(request.zoom()));

        var groups = mediaRepository.mapCells(criteria).stream().map(Group::of).toList();
        while (groups.size() > MAX_CLUSTERS) {
            groups = merge(groups);
        }
        groups = mergeClose(groups, request.zoom());
        var covers = covers(groups);
        return groups.stream() //
                .sorted(Comparator.comparingLong(Group::count).reversed()) //
                .map(g -> g.toDto(g.count() <= COVER_MAX_MEDIA ? covers.get(g.coverMediaId()) : null)) //
                .toList();
    }

    /** Lato della cella in radianti della proiezione di Mercatore (il mondo è largo 2π). */
    static double cellSize(int zoom) {
        return 2 * Math.PI * CELL_PX / (TILE_PX * Math.pow(2, zoom));
    }

    private static void validate(MediaMapRequestDto request) {
        if (request.zoom() == null || request.zoom() < 0 || request.zoom() > MAX_ZOOM) {
            throw new BadRequestException("zoom must be between 0 and " + MAX_ZOOM);
        }
        if (request.minLat() == null || request.maxLat() == null || request.minLon() == null || request.maxLon() == null) {
            throw new BadRequestException("the visible area is required");
        }
        if (request.minLat() > request.maxLat() || request.minLon() > request.maxLon()) {
            throw new BadRequestException("invalid visible area");
        }
    }

    /** Celle grandi il doppio: ogni gruppo finisce nella cella che contiene la sua. */
    private static List<Group> merge(List<Group> groups) {
        Map<List<Long>, Group> merged = new LinkedHashMap<>();
        for (var g : groups) {
            var key = List.of(Math.floorDiv(g.cx(), 2), Math.floorDiv(g.cy(), 2));
            merged.merge(key, g.moveTo(key.get(0), key.get(1)), Group::plus);
        }
        return new ArrayList<>(merged.values());
    }

    /**
     * Unisce i gruppi con i centri più vicini di {@link #MIN_DISTANCE_PX} pixel allo zoom richiesto: dal più numeroso,
     * ogni gruppo assorbe quelli troppo vicini al suo centro. Il centro si sposta con l'unione, quindi si ripete
     * finché nessuna coppia è troppo vicina.
     */
    private static List<Group> mergeClose(List<Group> groups, int zoom) {
        var minDistance = MIN_DISTANCE_PX / pixelsPerRadian(zoom);
        var current = groups;
        while (true) {
            var sorted = current.stream().sorted(Comparator.comparingLong(Group::count).reversed()).toList();
            List<Group> result = new ArrayList<>();
            var merged = false;
            for (var g : sorted) {
                var target = -1;
                for (int i = 0; i < result.size() && target < 0; i++) {
                    if (result.get(i).distance(g) < minDistance) {
                        target = i;
                    }
                }
                if (target < 0) {
                    result.add(g);
                } else {
                    result.set(target, result.get(target).plus(g));
                    merged = true;
                }
            }
            if (!merged) {
                return result;
            }
            current = result;
        }
    }

    /** Pixel per radiante della proiezione di Mercatore allo zoom dato. */
    private static double pixelsPerRadian(int zoom) {
        return TILE_PX * Math.pow(2, zoom) / (2 * Math.PI);
    }

    private Map<UUID, MediaSummaryDto> covers(List<Group> groups) {
        var ids = groups.stream().filter(g -> g.count() <= COVER_MAX_MEDIA).map(Group::coverMediaId).toList();
        return mediaService.toSummaries(mediaRepository.findVisibleByIds(ids)).stream() //
                .collect(Collectors.toMap(MediaSummaryDto::mediaId, Function.identity()));
    }

    private record Group(long cx, long cy, long count, double sumLat, double sumLon, double minLat, double maxLat,
                         double minLon, double maxLon, UUID coverMediaId, Instant coverTakenAt) {

        static Group of(MediaMapCellRow r) {
            return new Group(r.cx(), r.cy(), r.count(), r.sumLat(), r.sumLon(), r.minLat(), r.maxLat(), r.minLon(),
                    r.maxLon(), r.coverMediaId(), r.coverTakenAt());
        }

        Group moveTo(long x, long y) {
            return new Group(x, y, count, sumLat, sumLon, minLat, maxLat, minLon, maxLon, coverMediaId, coverTakenAt);
        }

        Group plus(Group o) {
            var newer = coverTakenAt == null || (o.coverTakenAt != null && o.coverTakenAt.isAfter(coverTakenAt));
            return new Group(cx, cy, count + o.count, sumLat + o.sumLat, sumLon + o.sumLon, //
                    Math.min(minLat, o.minLat), Math.max(maxLat, o.maxLat), //
                    Math.min(minLon, o.minLon), Math.max(maxLon, o.maxLon), //
                    newer ? o.coverMediaId : coverMediaId, newer ? o.coverTakenAt : coverTakenAt);
        }

        /** Distanza tra i centri in radianti della proiezione di Mercatore. */
        double distance(Group o) {
            return Math.hypot(x() - o.x(), y() - o.y());
        }

        private double x() {
            return Math.toRadians(sumLon / count);
        }

        private double y() {
            var lat = Math.toRadians(Math.max(-85, Math.min(85, sumLat / count)));
            return Math.log(Math.tan(Math.PI / 4 + lat / 2));
        }

        MediaClusterDto toDto(MediaSummaryDto cover) {
            return new MediaClusterDto(sumLat / count, sumLon / count, count, minLat, maxLat, minLon, maxLon, cover);
        }
    }
}
