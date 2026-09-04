package it.vitalegi.pathfinder.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import it.vitalegi.pathfinder.entity.MediaEntity;
import it.vitalegi.pathfinder.mapper.MediaMapper;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.List;
import java.util.UUID;

@ApplicationScoped
public class MediaService {
    @Inject
    MediaMapper mediaMapper;

    public MediaEntity getById(UUID id) {
        return mediaMapper.selectById(id);
    }

    public List<MediaEntity> findByContentType(String contentType) {
        return mediaMapper.selectList( //
                Wrappers.lambdaQuery(MediaEntity.class) //
                        .eq(MediaEntity::getContentType, contentType) //
                        .orderByDesc(MediaEntity::getCreateDate)
        );
    }

    public void save(MediaEntity media) {
        mediaMapper.insert(media);
    }
}
