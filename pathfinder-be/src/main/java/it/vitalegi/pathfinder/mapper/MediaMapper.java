package it.vitalegi.pathfinder.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import it.vitalegi.pathfinder.entity.MediaEntity;
import it.vitalegi.pathfinder.model.MediaSearchCriteria;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Mapper
public interface MediaMapper extends BaseMapper<MediaEntity> {
    List<MediaEntity> search(
            @Param("criteria") MediaSearchCriteria criteria,
            @Param("tagGroupCount") int tagGroupCount,
            @Param("sortDir") String sortDir,
            @Param("cursorTakenAt") Instant cursorTakenAt,
            @Param("cursorMediaId") UUID cursorMediaId,
            @Param("limit") int limit
    );
}