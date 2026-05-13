package com.movie.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("recommend_strategy")
public class RecommendStrategy {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String name;
    private Double minScore;
    private String yearPreference;
    private String genrePreference;
    private Integer status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}