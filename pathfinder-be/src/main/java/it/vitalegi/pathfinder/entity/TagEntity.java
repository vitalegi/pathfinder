package it.vitalegi.pathfinder.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import it.vitalegi.pathfinder.constant.TagSourceType;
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
@TableName("tag")
public class TagEntity {

    @TableId
    private UUID tagId;
    private TagSourceType source;
    private String namespace;
    private String name;
}