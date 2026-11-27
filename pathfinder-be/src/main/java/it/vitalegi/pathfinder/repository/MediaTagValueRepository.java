package it.vitalegi.pathfinder.repository;

import it.vitalegi.pathfinder.constant.MediaTagValueType;
import it.vitalegi.pathfinder.dto.AddMediaTagValueDto;
import it.vitalegi.pathfinder.dto.MediaTagDto;
import it.vitalegi.pathfinder.dto.MediaTagValueDto;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.jooq.DSLContext;
import org.jooq.Record;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import static it.vitalegi.pathfinder.generated.jooq.Tables.MEDIA;
import static it.vitalegi.pathfinder.generated.jooq.Tables.MEDIA_TAG_VALUE;
import static it.vitalegi.pathfinder.generated.jooq.Tables.TAG;

@ApplicationScoped
public class MediaTagValueRepository {

    @Inject
    DSLContext dsl;

    public void insert(AddMediaTagValueDto dto) {
        dsl.insertInto(MEDIA_TAG_VALUE)
                .set(MEDIA_TAG_VALUE.MEDIA_TAG_ID, dto.mediaTagId())
                .set(MEDIA_TAG_VALUE.MEDIA_ID, dto.mediaId())
                .set(MEDIA_TAG_VALUE.TAG_ID, dto.tagId())
                .set(MEDIA_TAG_VALUE.ENTRY_SOURCE, dto.entrySource())
                .set(MEDIA_TAG_VALUE.VALUE, dto.value())
                .execute();
    }

    public void deleteByMediaId(UUID mediaId) {
        dsl.deleteFrom(MEDIA_TAG_VALUE).where(MEDIA_TAG_VALUE.MEDIA_ID.eq(mediaId)).execute();
    }

    /** Rimuove solo i valori con l'origine indicata (es. AUTOMATIC), lasciando gli altri. */
    public void deleteByMediaIdAndEntrySource(UUID mediaId, MediaTagValueType entrySource) {
        dsl.deleteFrom(MEDIA_TAG_VALUE) //
                .where(MEDIA_TAG_VALUE.MEDIA_ID.eq(mediaId)) //
                .and(MEDIA_TAG_VALUE.ENTRY_SOURCE.eq(entrySource)) //
                .execute();
    }

    public void deleteByMediaIdAndTagId(UUID mediaId, UUID tagId) {
        dsl.deleteFrom(MEDIA_TAG_VALUE) //
                .where(MEDIA_TAG_VALUE.MEDIA_ID.eq(mediaId)) //
                .and(MEDIA_TAG_VALUE.TAG_ID.eq(tagId)) //
                .execute();
    }

    public Optional<UUID> findMediaTagValueByMediaAndTag(UUID mediaId, UUID tagId) {
        return dsl.select(MEDIA_TAG_VALUE.MEDIA_TAG_ID) //
                .from(MEDIA_TAG_VALUE) //
                .where(MEDIA_TAG_VALUE.MEDIA_ID.eq(mediaId)) //
                .and(MEDIA_TAG_VALUE.TAG_ID.eq(tagId)) //
                .fetchOptional(MEDIA_TAG_VALUE.MEDIA_TAG_ID);
    }


    public List<MediaTagDto> findByMediaIds(List<UUID> mediaIds) {
        return dsl.select(MEDIA_TAG_VALUE.fields()) //
                .select(TAG.NAMESPACE, TAG.NAME) //
                .from(MEDIA_TAG_VALUE) //
                .leftJoin(TAG).on(MEDIA_TAG_VALUE.TAG_ID.eq(TAG.TAG_ID)) //
                .where(MEDIA_TAG_VALUE.MEDIA_ID.in(mediaIds) //
                ).fetch().map(this::toMediaTagDto);
    }

    /**
     * Valori dei tag dei media indicati, raggruppati per media e in forma compatta.
     * Ordinati per tagId e valore, così la risposta è stabile.
     */
    public Map<UUID, List<MediaTagValueDto>> findValuesByMediaIds(List<UUID> mediaIds) {
        if (mediaIds.isEmpty()) {
            return Map.of();
        }
        return dsl.select(MEDIA_TAG_VALUE.MEDIA_ID, MEDIA_TAG_VALUE.TAG_ID, MEDIA_TAG_VALUE.VALUE) //
                .from(MEDIA_TAG_VALUE) //
                .where(MEDIA_TAG_VALUE.MEDIA_ID.in(mediaIds)) //
                .orderBy(MEDIA_TAG_VALUE.TAG_ID, MEDIA_TAG_VALUE.VALUE) //
                .fetch() //
                .stream() //
                .collect(Collectors.groupingBy(r -> r.get(MEDIA_TAG_VALUE.MEDIA_ID), //
                        Collectors.mapping(r -> new MediaTagValueDto(r.get(MEDIA_TAG_VALUE.TAG_ID), r.get(MEDIA_TAG_VALUE.VALUE)), //
                                Collectors.toList())));
    }

    private MediaTagDto toMediaTagDto(Record r) {
        return new MediaTagDto( //
                r.get(MEDIA_TAG_VALUE.MEDIA_TAG_ID), //
                r.get(MEDIA_TAG_VALUE.MEDIA_ID), //
                r.get(MEDIA_TAG_VALUE.ENTRY_SOURCE), //
                r.get(MEDIA_TAG_VALUE.TAG_ID), //
                r.get(TAG.NAMESPACE), //
                r.get(TAG.NAME), //
                r.get(MEDIA_TAG_VALUE.VALUE) //
        );
    }
}