package it.vitalegi.pathfinder.repository;

import it.vitalegi.pathfinder.constant.TagSourceType;
import it.vitalegi.pathfinder.dto.AddTagDto;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.jooq.DSLContext;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static it.vitalegi.pathfinder.generated.jooq.Tables.MEDIA_TAG_VALUE;
import static it.vitalegi.pathfinder.generated.jooq.Tables.TAG;

@ApplicationScoped
public class TagRepository {

    @Inject
    DSLContext dsl;

    public Optional<UUID> findId(TagSourceType source, String namespace, String name) {
        return dsl.select(TAG.TAG_ID) //
                .from(TAG) //
                .where(TAG.SOURCE.eq(source)) //
                .and(TAG.NAMESPACE.eq(namespace)) //
                .and(TAG.NAME.eq(name)) //
                .fetchOptional(TAG.TAG_ID);
    }

    public void insert(AddTagDto dto) {
        dsl.insertInto(TAG) //
                .set(TAG.TAG_ID, dto.tagId()) //
                .set(TAG.SOURCE, dto.source()) //
                .set(TAG.NAMESPACE, dto.namespace()) //
                .set(TAG.NAME, dto.name()) //
                .execute();
    }

    public void deleteById(UUID tagId) {
        dsl.deleteFrom(TAG).where(TAG.TAG_ID.eq(tagId)).execute();
    }

    public void deleteAll() {
        dsl.deleteFrom(TAG).execute();
    }
    public List<TagValueRow> findAllTagValues() {
        return dsl.selectDistinct(TAG.NAMESPACE, TAG.TAG_ID, TAG.NAME, TAG.SOURCE, MEDIA_TAG_VALUE.VALUE) //
                .from(TAG) //
                .join(MEDIA_TAG_VALUE).on(MEDIA_TAG_VALUE.TAG_ID.eq(TAG.TAG_ID)) //
                .where(TAG.NAMESPACE.notIn("EXIF")).orderBy(TAG.NAMESPACE, TAG.NAME, MEDIA_TAG_VALUE.VALUE) //
                .fetch(r -> //\
                        new TagValueRow(r.get(TAG.NAMESPACE), r.get(TAG.TAG_ID), r.get(TAG.NAME), r.get(TAG.SOURCE), r.get(MEDIA_TAG_VALUE.VALUE)));
    }

    @Transactional
    public UUID findOrInsertTag(TagSourceType source, String namespace, String name) {
        return findId(source, namespace, name).orElseGet(() -> insertTag(source, namespace, name));
    }

    private UUID insertTag(TagSourceType source, String namespace, String name) {
        var tagId = UUID.randomUUID();
        insert(new AddTagDto(tagId, source, namespace, name));
        return tagId;
    }
}