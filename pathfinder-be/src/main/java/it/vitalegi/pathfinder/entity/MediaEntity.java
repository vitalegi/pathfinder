package it.vitalegi.pathfinder.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import it.vitalegi.pathfinder.constant.Kind;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@TableName("media")
public class MediaEntity {

    @TableId
    private UUID mediaId;
    private String filename;
    private Kind kind;
    private Double gpsLatitude;
    private Double gpsLongitude;
    private Double gpsAltitude;
    private Integer width;
    private Integer height;
    private Long sizeBytes;
    private Integer durationMilliseconds;
    private String contentType;
    private Instant takenAt;
    private Instant createDate;
    private Instant lastUpdated;
    private Integer pipelineVersion;
    private String sha256;
}