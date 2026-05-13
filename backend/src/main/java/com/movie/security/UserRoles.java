package com.movie.security;

/**
 * 与表 sys_user.role、JWT claim role、Spring Security 前缀 ROLE_ 对齐。
 * USER：普通注册用户；ADMIN：管理员；EDITOR：可维护片库/策略；PROFESSIONAL：专业电影人（评论区展示「电影人」标识）。
 */
public final class UserRoles {

    public static final String USER = "USER";
    public static final String ADMIN = "ADMIN";
    public static final String EDITOR = "EDITOR";
    public static final String PROFESSIONAL = "PROFESSIONAL";

    private UserRoles() {
    }

    /**
     * 评论区「电影人」徽章：专业电影人角色，或与片库编辑共用的 EDITOR（见需求说明）。
     */
    public static boolean isFilmProfessional(String role) {
        return PROFESSIONAL.equals(role) || EDITOR.equals(role);
    }
}
