package it.vitalegi.pathfinder.repository;

import it.vitalegi.pathfinder.dto.AddMediaTagValueDto;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.jooq.DSLContext;

import java.util.UUID;

import static it.vitalegi.pathfinder.generated.jooq.Tables.MEDIA_TAG_VALUE;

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
}