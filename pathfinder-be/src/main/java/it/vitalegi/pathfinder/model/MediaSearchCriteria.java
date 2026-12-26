package it.vitalegi.pathfinder.model;

import it.vitalegi.pathfinder.constant.PostFilter;

import it.vitalegi.pathfinder.constant.Kind;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Parametri della query di ricerca dei media ({@code MediaMapper.search}).
 * {@code cursorTakenAt}/{@code cursorMediaId} sono la posizione dell'ultimo media della pagina precedente,
 * {@code limit} il numero massimo di righe da leggere. {@code takenMonth}/{@code takenDay} filtrano per giorno e mese
 * di scatto in Europe/Rome, in qualunque anno. Gli stessi filtri servono alla mappa ({@code MediaMapper.mapCells}).
 */
public record MediaSearchCriteria(
        List<TagFilter> tagFilters,
        List<Kind> kinds,
        Instant takenAfter,
        Instant takenBefore,
        Integer minWidth,
        Integer maxWidth,
        Integer minHeight,
        Integer maxHeight,
        Double minLat,
        Double maxLat,
        Double minLon,
        Double maxLon,
        Integer takenMonth,
        Integer takenDay,
        Boolean interesting,
        PostFilter post,
        boolean ascending,
        Instant cursorTakenAt,
        UUID cursorMediaId,
        int limit,
        // solo per la mappa: grandezza della cella della griglia, in radianti della proiezione di Mercatore
        Double cellSize
) {
    public record TagFilter(UUID tagId, List<String> values) {
    }
}
