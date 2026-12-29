package it.vitalegi.pathfinder.service;

import io.quarkus.test.junit.QuarkusTest;
import it.vitalegi.pathfinder.constant.Kind;
import it.vitalegi.pathfinder.dto.MediaClusterDto;
import it.vitalegi.pathfinder.dto.MediaMapRequestDto;
import it.vitalegi.pathfinder.util.MediaUtil;
import jakarta.inject.Inject;
import jakarta.ws.rs.BadRequestException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Mappa dei media (issue #67): gruppi dei media nell'area visibile. */
@QuarkusTest
class MediaMapServiceTest {

    private static final Instant T = Instant.parse("2026-08-02T10:00:00Z");

    @Inject
    MediaMapService mediaMapService;
    @Inject
    MediaTrashService mediaTrashService;
    @Inject
    MediaUtil mediaUtil;

    @AfterEach
    void cleanup() {
        mediaUtil.cleanup();
    }

    @Test
    void clusters_distantPlaces_oneGroupEach_withAverageCenterAndBounds() {
        mediaUtil.insertMediaAt(45.0000, 8.0000, Kind.IMAGE, T);
        mediaUtil.insertMediaAt(45.0002, 8.0004, Kind.IMAGE, T);
        mediaUtil.insertMediaAt(41.9000, 12.5000, Kind.IMAGE, T);

        var clusters = byCount(mediaMapService.clusters(request(36, 47, 6, 19, 10, null)));

        assertEquals(2, clusters.size());
        var milan = clusters.getFirst();
        assertEquals(2, milan.count());
        assertEquals(45.0001, milan.latitude(), 1e-9);
        assertEquals(8.0002, milan.longitude(), 1e-9);
        assertEquals(List.of(45.0000, 45.0002, 8.0000, 8.0004), List.of(milan.minLat(), milan.maxLat(), milan.minLon(), milan.maxLon()));
        assertEquals(1, clusters.get(1).count());
    }

    @Test
    void clusters_lowZoom_nearbyPlacesInOneGroup() {
        // stessa cella allo zoom 3 (celle di circa 5,6 gradi), lontano dai bordi
        mediaUtil.insertMediaAt(44.5, 8.0, Kind.IMAGE, T);
        mediaUtil.insertMediaAt(44.6, 8.1, Kind.IMAGE, T);

        var clusters = mediaMapService.clusters(request(36, 47, 6, 19, 3, null));

        assertEquals(1, clusters.size());
        assertEquals(2, clusters.getFirst().count());
    }

    @Test
    void clusters_centersCloserThanTheMinimumDistance_oneGroup() {
        // allo zoom 10 il confine tra due celle cade a 8,0420 di longitudine: i due media sono in celle diverse
        // ma a meno di 3 pixel l'uno dall'altro
        mediaUtil.insertMediaAt(45.01, 8.0410, Kind.IMAGE, T);
        mediaUtil.insertMediaAt(45.01, 8.0430, Kind.IMAGE, T);

        var clusters = mediaMapService.clusters(request(36, 47, 6, 19, 10, null));

        assertEquals(1, clusters.size());
        assertEquals(2, clusters.getFirst().count());
        assertEquals(8.0420, clusters.getFirst().longitude(), 1e-9);
    }

    @Test
    void clusters_centersFartherThanTheMinimumDistance_separateGroups() {
        // allo zoom 10 un grado di longitudine è circa 1456 pixel: 0,07 gradi sono circa 102 pixel
        mediaUtil.insertMediaAt(45.01, 8.0, Kind.IMAGE, T);
        mediaUtil.insertMediaAt(45.01, 8.07, Kind.IMAGE, T);

        var clusters = mediaMapService.clusters(request(36, 47, 6, 19, 10, null));

        assertEquals(2, clusters.size());
    }

    @Test
    void clusters_chainOfCloseGroups_noCentersCloserThanTheMinimumDistance() {
        // una fila di media a circa 40 pixel l'uno dall'altro: dopo l'unione nessuna coppia di centri è troppo vicina
        for (int i = 0; i < 20; i++) {
            mediaUtil.insertMediaAt(45.01, 8.0 + i * 0.0275, Kind.IMAGE, T);
        }

        var clusters = mediaMapService.clusters(request(36, 47, 6, 19, 10, null));

        assertEquals(20, clusters.stream().mapToLong(MediaClusterDto::count).sum());
        double pxPerDegree = 512 * Math.pow(2, 10) / 360;
        for (var a : clusters) {
            for (var b : clusters) {
                if (a != b) {
                    var px = Math.abs(a.longitude() - b.longitude()) * pxPerDegree;
                    assertTrue(px >= MediaMapService.MIN_DISTANCE_PX, "centri a " + px + " px");
                }
            }
        }
    }

    @Test
    void clusters_moreThan50Places_atMost50Groups_withEveryMedia() {
        for (int i = 0; i < 60; i++) {
            mediaUtil.insertMediaAt(45.0, 6.0 + i * 0.2, Kind.IMAGE, T);
        }

        var clusters = mediaMapService.clusters(request(40, 50, 5, 19, 12, null));

        assertTrue(clusters.size() <= MediaMapService.MAX_CLUSTERS, "gruppi: " + clusters.size());
        assertEquals(60, clusters.stream().mapToLong(MediaClusterDto::count).sum());
    }

    @Test
    void clusters_everyGroupHasACover_theMostRecentMedia() {
        mediaUtil.insertMediaAt(45.0, 8.0, Kind.IMAGE, T.minusSeconds(60));
        var recent = mediaUtil.insertMediaAt(45.0, 8.0, Kind.IMAGE, T);
        UUID recentInLargeGroup = null;
        for (int i = 0; i < 51; i++) {
            recentInLargeGroup = mediaUtil.insertMediaAt(41.9, 12.5, Kind.IMAGE, T.plusSeconds(i));
        }

        var clusters = byCount(mediaMapService.clusters(request(36, 47, 6, 19, 10, null)));

        assertEquals(51, clusters.getFirst().count());
        assertEquals(recentInLargeGroup, clusters.getFirst().cover().mediaId());
        assertEquals(recent, clusters.get(1).cover().mediaId());
    }

    @Test
    void clusters_onlyVisibleMediaWithPositionInTheAreaAndMatchingTheFilters() {
        var image = mediaUtil.insertMediaAt(45.0, 8.0, Kind.IMAGE, T);
        mediaUtil.insertMediaAt(45.0, 8.0, Kind.VIDEO, T);
        mediaUtil.insertMediaAt(30.0, 8.0, Kind.IMAGE, T);
        mediaUtil.insertMediaAt(null, null, Kind.IMAGE, T);
        var trashed = mediaUtil.insertMediaAt(45.0, 8.0, Kind.IMAGE, T);
        mediaTrashService.delete(List.of(trashed));

        var clusters = mediaMapService.clusters(request(36, 47, 6, 19, 10, List.of(Kind.IMAGE)));

        assertEquals(1, clusters.size());
        assertEquals(1, clusters.getFirst().count());
        assertEquals(image, clusters.getFirst().cover().mediaId());
    }

    @Test
    void clusters_invalidRequest_badRequest() {
        assertThrows(BadRequestException.class, () -> mediaMapService.clusters(request(36, 47, 6, 19, null, null)));
        assertThrows(BadRequestException.class, () -> mediaMapService.clusters(request(36, 47, 6, 19, 30, null)));
        assertThrows(BadRequestException.class, () -> mediaMapService.clusters(request(47, 36, 6, 19, 10, null)));
        assertThrows(BadRequestException.class, () -> mediaMapService.clusters(request(36, 47, 19, 6, 10, null)));
    }

    private static List<MediaClusterDto> byCount(List<MediaClusterDto> clusters) {
        return clusters.stream().sorted(Comparator.comparingLong(MediaClusterDto::count).reversed()).toList();
    }

    private static MediaMapRequestDto request(double minLat, double maxLat, double minLon, double maxLon, Integer zoom, List<Kind> kinds) {
        return new MediaMapRequestDto(null, kinds, null, null, null, null, minLat, maxLat, minLon, maxLon, zoom);
    }

}
