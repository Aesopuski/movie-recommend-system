package com.movie.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("comment_report")
public class CommentReport {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long reviewId;
    private Long reporterId;
    private String reason;
    private Integer status; // 0:待审核, 1:同意并删除评论, 2:拒绝/忽略举报
    private LocalDateTime createTime;
}
