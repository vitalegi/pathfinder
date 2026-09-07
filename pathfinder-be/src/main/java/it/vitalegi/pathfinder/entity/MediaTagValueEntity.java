package it.vitalegi.pathfinder.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import it.vitalegi.pathfinder.constant.MediaTagValueType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@TableName("media_tag_value")
public class MediaTagValueEntity {

    @TableId
    private UUID mediaTagId;
    private UUID mediaId;
    private MediaTagValueType entrySource;
    private UUID tagId;
    private String value;
}