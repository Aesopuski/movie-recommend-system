package com.movie.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class MovieReviewDto {
    private Long id;
    private String username;
    private Integer rating;
    private String comment;
    private LocalDateTime watchTime;
    /** 发表评论用户的角色，如 USER / ADMIN / PROFESSIONAL */
    private String userRole;
    /** 是否在评论区展示「电影人」标识（PROFESSIONAL 或 EDITOR） */
    private boolean professional;
    // 💡 新增字段：用于展示楼中楼
    private Long parentId;
    private String replyToUsername;
    private List<MovieReviewDto> replies = new ArrayList<>(); // 存放它的子评论
}
