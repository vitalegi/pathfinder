package it.vitalegi.pathfinder.repository;

import it.vitalegi.pathfinder.dto.AddMediaDto;
import it.vitalegi.pathfinder.dto.MediaDto;
import it.vitalegi.pathfinder.generated.jooq.tables.pojos.Media;
import it.vitalegi.pathfinder.model.MediaSearchCriteria;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.jooq.Record1;
import org.jooq.Select;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static it.vitalegi.pathfinder.generated.jooq.Tables.MEDIA;
import static it.vitalegi.pathfinder.generated.jooq.tables.MediaTagValue.MEDIA_TAG_VALUE;
import static org.jooq.impl.DSL.countDistinct;

@ApplicationScoped
public class MediaRepository {

    @Inject
    DSLContext dsl;

    public Optional<Media> findBySha256(String sha256) {
        return dsl.selectFrom(MEDIA).where(MEDIA.SHA256.eq(sha256)).fetchOptionalInto(Media.class);
    }

    public void insert(AddMediaDto media) {
        dsl.insertInto(MEDIA) //
                .set(MEDIA.MEDIA_ID, media.mediaId()) //
                .set(MEDIA.FILENAME, media.filename()) //
                .set(MEDIA.KIND, media.kind()) //
                .set(MEDIA.GPS_LATITUDE, media.gpsLatitude()) //
                .set(MEDIA.GPS_LONGITUDE, media.gpsLongitude()) //
                .set(MEDIA.GPS_ALTITUDE, media.gpsAltitude()) //
                .set(MEDIA.WIDTH, media.width()) //
                .set(MEDIA.HEIGHT, media.height()) //
                .set(MEDIA.SIZE_BYTES, media.sizeBytes()) //
                .set(MEDIA.DURATION_MILLISECONDS, media.durationMilliseconds()) //
                .set(MEDIA.CONTENT_TYPE, media.contentType()) //
                .set(MEDIA.TAKEN_AT, media.takenAt()) //
                .set(MEDIA.SHA256, media.sha256()) //
                .set(MEDIA.PIPELINE_VERSION, media.pipelineVersion()) //

                .set(MEDIA.CREATE_DATE, Instant.now()) //
                .set(MEDIA.LAST_UPDATED, Instant.now()) //
                .execute();
    }

    public void update(UUID mediaId, AddMediaDto media) {
        dsl.update(MEDIA) //
                .set(MEDIA.FILENAME, media.filename()) //
                .set(MEDIA.KIND, media.kind()) //
                .set(MEDIA.GPS_LATITUDE, media.gpsLatitude()) //
                .set(MEDIA.GPS_LONGITUDE, media.gpsLongitude()) //
                .set(MEDIA.GPS_ALTITUDE, media.gpsAltitude()) //
                .set(MEDIA.WIDTH, media.width()) //
                .set(MEDIA.HEIGHT, media.height()) //
                .set(MEDIA.SIZE_BYTES, media.sizeBytes()) //
                .set(MEDIA.DURATION_MILLISECONDS, media.durationMilliseconds()) //
                .set(MEDIA.CONTENT_TYPE, media.contentType()) //
                .set(MEDIA.TAKEN_AT, media.takenAt()) //
                .set(MEDIA.SHA256, media.sha256()) //
                .set(MEDIA.PIPELINE_VERSION, media.pipelineVersion()) //

                .set(MEDIA.LAST_UPDATED, Instant.now()) //

                .where(MEDIA.MEDIA_ID.eq(mediaId)).execute();
    }

    public void deleteById(UUID mediaId) {
        dsl.deleteFrom(MEDIA).where(MEDIA.MEDIA_ID.eq(mediaId)).execute();
    }

    public void deleteAll() {
        dsl.deleteFrom(MEDIA).execute();
    }

    public Select<Record1<UUID>> matchingMediaIds(List<MediaSearchCriteria.TagFilter> tagFilters) {
        var tagConditions = tagFilters.stream().map(tf -> MEDIA_TAG_VALUE.TAG_ID.eq(tf.tagId()).and(MEDIA_TAG_VALUE.VALUE.in(tf.values()))).reduce(Condition::or).orElseThrow();

        return dsl.select(MEDIA_TAG_VALUE.MEDIA_ID).from(MEDIA_TAG_VALUE).where(tagConditions).groupBy(MEDIA_TAG_VALUE.MEDIA_ID).having(countDistinct(MEDIA_TAG_VALUE.TAG_ID).eq(tagFilters.size()));
    }

    public List<MediaDto> findByMediaIds(List<UUID> mediaIds) {
        return dsl.selectFrom(MEDIA) //
                .where( //
                        MEDIA.MEDIA_ID.in(mediaIds) //
                ).fetch().map(this::toMedia);
    }

    private MediaDto toMedia(Record r) {
        return new MediaDto( //
                r.get(MEDIA.MEDIA_ID), //
                r.get(MEDIA.FILENAME), //
                r.get(MEDIA.KIND), //
                r.get(MEDIA.GPS_LATITUDE), //
                r.get(MEDIA.GPS_LONGITUDE), //
                r.get(MEDIA.GPS_ALTITUDE), //
                r.get(MEDIA.TAKEN_AT), //
                r.get(MEDIA.WIDTH), //
                r.get(MEDIA.HEIGHT), //
                r.get(MEDIA.SIZE_BYTES), //
                r.get(MEDIA.DURATION_MILLISECONDS), //
                r.get(MEDIA.CONTENT_TYPE) //
        );
    }
}