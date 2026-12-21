package it.vitalegi.pathfinder.repository;

import it.vitalegi.pathfinder.constant.TagSourceType;
import it.vitalegi.pathfinder.dto.AddTagDto;
import it.vitalegi.pathfinder.mapper.TagMapper;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class TagRepository {

    @Inject
    TagMapper mapper;

    public Optional<UUID> findId(TagSourceType source, String namespace, String name) {
        return Optional.ofNullable(mapper.findId(source, namespace, name));
    }

    public Optional<AddTagDto> findById(UUID tagId) {
        return Optional.ofNullable(mapper.findById(tagId));
    }

    public void insert(AddTagDto dto) {
        mapper.insert(dto);
    }

    public void deleteById(UUID tagId) {
        mapper.deleteById(tagId);
    }

    public void deleteAll() {
        mapper.deleteAll();
    }

    public List<TagValueRow> findAllTagValues() {
        return mapper.findAllTagValues();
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
