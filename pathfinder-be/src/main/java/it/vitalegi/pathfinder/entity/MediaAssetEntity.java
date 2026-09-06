package it.vitalegi.pathfinder.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import it.vitalegi.pathfinder.constant.MediaAssetType;
import it.vitalegi.pathfinder.constant.MediaType;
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
@TableName("media_asset")
public class MediaAssetEntity {

    @TableId
    private UUID mediaAssetId;
    private MediaAssetType mediaAssetType;
    private MediaType type;
    private UUID mediaId;
    private Integer width;
    private Integer height;
    private Long sizeBytes;
    private String contentType;
    private String storagePath;
}