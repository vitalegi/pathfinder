package it.vitalegi.pathfinder.service;

import it.vitalegi.pathfinder.constant.MediaTagValueType;
import it.vitalegi.pathfinder.constant.TagSourceType;
import it.vitalegi.pathfinder.dto.AddMediaTagValueDto;
import it.vitalegi.pathfinder.repository.MediaTagValueRepository;
import it.vitalegi.pathfinder.repository.TagRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.jboss.logging.Logger;

import java.util.UUID;

@ApplicationScoped
public class MediaTagService {

    @Inject
    Logger log;
    @Inject
    TagRepository tagRepository;
    @Inject
    MediaTagValueRepository mediaTagValueRepository;

    @Transactional
    public void addUserTag(UUID mediaId, String namespace, String name, String value) {
        name = name.trim();
        value = value.trim();
        var tagId = tagRepository.findOrInsertTag(TagSourceType.USER, namespace, name);
        var mediaTagValueId = mediaTagValueRepository.findMediaTagValueByMediaAndTag(mediaId, tagId).orElse(null);
        if (mediaTagValueId != null) {
            return;
        }
        mediaTagValueRepository.insert(new AddMediaTagValueDto(UUID.randomUUID(), mediaId, tagId, MediaTagValueType.USER_INPUT, value));
    }

    public void removeUserTag(UUID mediaId, UUID tagId) {
        mediaTagValueRepository.deleteByMediaIdAndTagId(mediaId, tagId);
    }
}

