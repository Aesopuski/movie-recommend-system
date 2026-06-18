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

    // 💡 新增字段：点赞、点踩数据
    private Integer likeCount = 0;
    private Integer dislikeCount = 0;
    private Integer userLikeType = 0; // 0:无 1:点赞 2:点踩

    // 兼容原有的构造器调用，防止 @AllArgsConstructor 冲突
    public MovieReviewDto(Long id, String username, Integer rating, String comment,
                          LocalDateTime watchTime, String userRole, boolean professional,
                          Long parentId, String replyToUsername, List<MovieReviewDto> replies) {
        this.id = id;
        this.username = username;
        this.rating = rating;
        this.comment = comment;
        this.watchTime = watchTime;
        this.userRole = userRole;
        this.professional = professional;
        this.parentId = parentId;
        this.replyToUsername = replyToUsername;
        this.replies = replies;
    }
}
