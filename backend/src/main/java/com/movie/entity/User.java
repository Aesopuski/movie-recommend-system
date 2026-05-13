package com.movie.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("sys_user")
public class User {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String username;
    private String password;
    private String role;
    private String email;
    private String avatar;
    // 在 User.java 中加入：
    private String preferenceTags; // 用户的偏好标签（例如："科幻,悬疑"）
    @TableLogic
    private Integer is_deleted;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}