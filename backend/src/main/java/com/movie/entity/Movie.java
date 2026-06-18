package com.movie.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@TableName("movie_info")
public class Movie implements Serializable { // 💡 加上了通行证

    private static final long serialVersionUID = 1L; // 💡 序列化防弹衣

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

    // 电影分类标签（例如："科幻,动作,冒险"）
    private String genre;

    private Integer isDeleted;

    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}