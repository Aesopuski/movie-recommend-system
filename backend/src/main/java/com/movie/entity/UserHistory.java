package com.movie.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("user_history")
public class UserHistory {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private Long movieId;
    private LocalDateTime watchTime;
    private Integer rating;
    private String comment;
    private Long parentId;
    private String replyToUsername;
    private Integer isDislike;
}