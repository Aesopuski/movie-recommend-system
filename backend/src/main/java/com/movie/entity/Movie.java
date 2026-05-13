package com.movie.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("movie_info")
public class Movie {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String title;
    private String director;
    private String actors;
    private Double score;
    private String posterUrl;
    private String description;
    private Integer year;
    private String country;
    private Integer duration;
    // 在 Movie.java 中加入：
    private String genre; // 电影分类标签（例如："科幻,动作,冒险"）
    @TableLogic
    private Integer is_deleted;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}