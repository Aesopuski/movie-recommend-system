package com.movie.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("sys_user")
public class User implements Serializable { // 💡 加上了通行证

    private static final long serialVersionUID = 1L; // 💡 序列化防弹衣

    @TableId(type = IdType.AUTO)
    private Long id;
    private String username;
    private String password;
    private String role;
    private String email;
    private String avatar;
    private String nickname;
    private String gender;
    private LocalDate birthday;
    private String phone;
    private String location;
    private String bio;
    private String signature;
    private String website;
    private String occupation;
    private LocalDateTime lastLoginTime;

    // 用户的偏好标签（例如："科幻,悬疑"）
    private String preferenceTags;

    private Integer criticStatus;
    private String criticApplyReason;

    @TableLogic
    private Integer isDeleted; // 💡 修复了驼峰命名

    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
