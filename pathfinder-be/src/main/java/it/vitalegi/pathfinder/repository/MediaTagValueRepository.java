package it.vitalegi.pathfinder.repository;

import it.vitalegi.pathfinder.constant.MediaTagValueType;
import it.vitalegi.pathfinder.dto.AddMediaTagValueDto;
import it.vitalegi.pathfinder.dto.MediaTagDto;
import it.vitalegi.pathfinder.dto.MediaTagValueDto;
import it.vitalegi.pathfinder.mapper.MediaTagValueMapper;
import it.vitalegi.pathfinder.mapper.MediaTagValueRow;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@ApplicationScoped
public class MediaTagValueRepository {

    @Inject
    MediaTagValueMapper mapper;

    public void insert(AddMediaTagValueDto dto) {
        mapper.insert(dto);
    }

    public void deleteByMediaId(UUID mediaId) {
        mapper.deleteByMediaId(mediaId);
    }

    /** Rimuove solo i valori con l'origine indicata (es. AUTOMATIC), lasciando gli altri. */
    public void deleteByMediaIdAndEntrySource(UUID mediaId, MediaTagValueType entrySource) {
        mapper.deleteByMediaIdAndEntrySource(mediaId, entrySource);
    }

    public void deleteByMediaIdAndTagId(UUID mediaId, UUID tagId) {
        mapper.deleteByMediaIdAndTagId(mediaId, tagId);
    }

    public Optional<UUID> findMediaTagValueByMediaAndTag(UUID mediaId, UUID tagId) {
        return Optional.ofNullable(mapper.findMediaTagIdByMediaAndTag(mediaId, tagId));
    }

    public List<MediaTagDto> findByMediaIds(List<UUID> mediaIds) {
        if (mediaIds.isEmpty()) {
            return List.of();
        }
        return mapper.findByMediaIds(mediaIds);
    }

    /**
     * Valori dei tag dei media indicati, raggruppati per media e in forma compatta.
     * Ordinati per tagId e valore, così la risposta è stabile.
     */
    public Map<UUID, List<MediaTagValueDto>> findValuesByMediaIds(List<UUID> mediaIds) {
        if (mediaIds.isEmpty()) {
            return Map.of();
        }
        return mapper.findValuesByMediaIds(mediaIds).stream() //
                .collect(Collectors.groupingBy(MediaTagValueRow::mediaId, //
                        Collectors.mapping(r -> new MediaTagValueDto(r.tagId(), r.value()), Collectors.toList())));
    }
}
