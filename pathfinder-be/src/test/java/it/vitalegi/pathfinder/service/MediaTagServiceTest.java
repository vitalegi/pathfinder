package it.vitalegi.pathfinder.service;

import io.quarkus.test.junit.QuarkusTest;
import it.vitalegi.pathfinder.constant.MediaTagValueType;
import it.vitalegi.pathfinder.constant.TagSourceType;
import it.vitalegi.pathfinder.dto.AddTagDto;
import it.vitalegi.pathfinder.repository.MediaTagValueRepository;
import it.vitalegi.pathfinder.repository.TagRepository;
import it.vitalegi.pathfinder.util.MediaUtil;
import jakarta.inject.Inject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

@QuarkusTest
public class MediaTagServiceTest {

    @Inject
    MediaUtil mediaUtil;
    @Inject
    MediaTagValueRepository mediaTagValueRepository;
    @Inject
    TagRepository tagRepository;
    @Inject
    MediaTagService mediaTagService;

    @BeforeEach
    void init() {
        mediaUtil.cleanup();
    }

    @Test
    void when_addUserTag_given_newMediaTag_then_TagAndMediaTagAreAdded() {
        var media1 = mediaUtil.insertMedia();
        mediaTagService.addUserTag(media1, "ns", "a", "b");
        var mediaTags = mediaTagValueRepository.findByMediaIds(List.of(media1));
        assertEquals(1, mediaTags.size());
        var mediaTag = mediaTags.getFirst();
        assertEquals("ns", mediaTag.namespace());
        assertEquals("a", mediaTag.name());
        assertEquals("b", mediaTag.value());
        assertEquals(media1, mediaTag.mediaId());
        assertEquals(MediaTagValueType.USER_INPUT, mediaTag.entrySource());

        var tagId = tagRepository.findId(TagSourceType.USER, "ns", "a").get();
        assertEquals(tagId, mediaTag.tagId());
    }

    @Test
    void when_addUserTag_given_newMediaTagButTagAlreadyExists_then_mediaTagIsAdded() {
        var media1 = mediaUtil.insertMedia();
        var tagId = tagRepository.findOrInsertTag(TagSourceType.USER, "ns", "a");

        mediaTagService.addUserTag(media1, "ns", "a", "b");
        var mediaTags = mediaTagValueRepository.findByMediaIds(List.of(media1));
        var mediaTag = mediaTags.getFirst();
        assertEquals("ns", mediaTag.namespace());
        assertEquals("a", mediaTag.name());
        assertEquals("b", mediaTag.value());
        assertEquals(media1, mediaTag.mediaId());
        assertEquals(MediaTagValueType.USER_INPUT, mediaTag.entrySource());

        assertEquals(tagId, mediaTag.tagId());
    }

    @Test
    void when_addUserTag_given_existingMediaTag_then_nothingIsDone() {
        var media1 = mediaUtil.insertMedia();
        mediaTagService.addUserTag(media1, "ns", "a", "b");
        var mediaTags = mediaTagValueRepository.findByMediaIds(List.of(media1));
        assertEquals(1, mediaTags.size());

        mediaTagService.addUserTag(media1, "ns", "a", "b");
        mediaTags = mediaTagValueRepository.findByMediaIds(List.of(media1));
        assertEquals(1, mediaTags.size());
    }

    @Test
    void when_removeUserTag_given_MediaTagExists_then_MediaTagIsRemoved() {
        var media1 = mediaUtil.insertMedia();
        mediaTagService.addUserTag(media1, "ns", "a", "b");
        var mediaTag = mediaTagValueRepository.findByMediaIds(List.of(media1)).getFirst();

        mediaTagService.removeUserTag(media1, mediaTag.tagId());

        var mediaTags = mediaTagValueRepository.findByMediaIds(List.of(media1));
        assertEquals(0, mediaTags.size());
    }

    @Test
    void when_removeUserTag_given_MediaTagDoesNotExist_then_nothingIsDone() {
        var media1 = mediaUtil.insertMedia();
        var tag = new AddTagDto(UUID.randomUUID(), TagSourceType.USER, "ns", "a");
        tagRepository.insert(tag);

        mediaTagService.removeUserTag(media1, tag.tagId());

        var mediaTags = mediaTagValueRepository.findByMediaIds(List.of(media1));
        assertEquals(0, mediaTags.size());
    }
}
