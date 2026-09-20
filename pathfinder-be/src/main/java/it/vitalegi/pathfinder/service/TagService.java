package it.vitalegi.pathfinder.service;

import it.vitalegi.pathfinder.dto.TagDto;
import it.vitalegi.pathfinder.dto.TagNamespaceDto;
import it.vitalegi.pathfinder.repository.TagRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.ArrayList;
import java.util.List;

@ApplicationScoped
public class TagService {
    @Inject
    TagRepository tagRepository;

    public List<TagNamespaceDto> getTagFilters() {
        var rows = tagRepository.findAllTagValues();

        List<TagNamespaceDto> result = new ArrayList<>();
        TagNamespaceDto currentNamespace = null;
        TagDto currentTag = null;

        for (var row : rows) {
            if (currentNamespace == null || !currentNamespace.namespace().equals(row.namespace())) {
                currentNamespace = new TagNamespaceDto(row.namespace(), new ArrayList<>());
                result.add(currentNamespace);
                currentTag = null;
            }
            if (currentTag == null || !currentTag.tagId().equals(row.tagId())) {
                currentTag = new TagDto(row.tagId(), row.name(), row.source(), new ArrayList<>());
                currentNamespace.tags().add(currentTag);
            }
            currentTag.values().add(row.value());
        }
        return result;
    }

}
