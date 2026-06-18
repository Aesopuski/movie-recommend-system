package com.movie.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.movie.entity.Movie;
import com.movie.entity.User;
import com.movie.entity.UserFavorite;
import com.movie.entity.UserHistory;
import com.movie.mapper.UserFavoriteMapper;
import com.movie.mapper.UserHistoryMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 混合推荐：向量相似度（可选）+ 关键词/类型匹配 + 用户收藏与观影历史加权，
 * 与开题报告中“混合检索、用户画像与历史行为”方向一致。
 */
@Service
public class SmartRecommendService {

    @Autowired
    private MovieService movieService;

    @Autowired
    private VectorStoreService vectorStoreService;

    @Autowired
    private UserFavoriteMapper userFavoriteMapper;

    @Autowired
    private UserHistoryMapper userHistoryMapper;

    @Autowired
    private UserService userService;

    public List<Movie> recommend(String keyword, String genre, Long userId, int limit) {
        String q = StringUtils.hasText(keyword) ? keyword.trim() : "";
        String g = StringUtils.hasText(genre) ? genre.trim() : "";

        User user = null;
        if (userId != null) {
            user = userService.getById(userId);
        }

        // 1. 获取向量库检索结果 (如果有关键词)
        List<Movie> vectorPool = Collections.emptyList();
        if (vectorStoreService.isVectorSearchAvailable() && StringUtils.hasText(q)) {
            vectorPool = vectorStoreService.searchSimilarMovies(q, 40);
        }

        // 2. 获取数据库候选池 (避免 OOM，最多拉取 1000 条)
        QueryWrapper<Movie> wrapper = new QueryWrapper<>();
        if (StringUtils.hasText(q)) {
            wrapper.and(w -> w.like("title", q)
                    .or().like("description", q)
                    .or().like("director", q)
                    .or().like("genre", q)
                    .or().like("actors", q));
        }
        if (StringUtils.hasText(g)) {
            wrapper.like("genre", g);
        }
        if (!StringUtils.hasText(q) && !StringUtils.hasText(g)) {
            // 💡增强冷启动：如果没有明确搜索词，则利用用户的偏好标签作为过滤条件
            if (user != null && StringUtils.hasText(user.getPreferenceTags())) {
                String[] tags = user.getPreferenceTags().split(",");
                wrapper.and(w -> {
                    for (int i = 0; i < tags.length; i++) {
                        if (i == 0) w.like("genre", tags[i].trim());
                        else w.or().like("genre", tags[i].trim());
                    }
                    // ✅ 直接删掉了 return w;
                });
            }
            wrapper.orderByDesc("score"); // 取高分电影
        }
        wrapper.last("LIMIT 1000");
        List<Movie> dbCandidates = movieService.list(wrapper);

        // 3. 合并候选池并去重
        Map<Long, Movie> candidateMap = new HashMap<>();
        for (Movie m : dbCandidates) {
            candidateMap.put(m.getId(), m);
        }
        for (Movie m : vectorPool) {
            candidateMap.put(m.getId(), m);
        }
        List<Movie> candidates = new ArrayList<>(candidateMap.values());

        if (candidates.isEmpty()) {
            return List.of();
        }

        // 4. 获取用户偏好 (仅用于加权，不扩展候选池)
        Set<Long> favoritedIds = new HashSet<>();
        Set<Long> historyIds = new HashSet<>();
        Set<Long> dislikedIds = new HashSet<>();
        if (userId != null) {
            for (UserFavorite f : userFavoriteMapper.selectList(new QueryWrapper<UserFavorite>().eq("user_id", userId))) {
                favoritedIds.add(f.getMovieId());
            }
            for (UserHistory h : userHistoryMapper.selectList(new QueryWrapper<UserHistory>().eq("user_id", userId))) {
                if (h.getIsDislike() != null && h.getIsDislike() == 1) {
                    dislikedIds.add(h.getMovieId());
                } else {
                    historyIds.add(h.getMovieId());
                }
            }
        }

        // 5. 对候选池进行打分
        Map<Long, Double> scoreMap = new HashMap<>();
        for (Movie m : candidates) {
            scoreMap.put(m.getId(), baseScore(m));
        }

        if (StringUtils.hasText(q)) {
            String lower = q.toLowerCase(Locale.ROOT);
            String[] tokens = lower.split("\\s+");
            for (Movie m : candidates) {
                scoreMap.merge(m.getId(), textMatchScore(m, tokens, lower), Double::sum);
            }
        }

        if (StringUtils.hasText(g)) {
            String gl = g.toLowerCase(Locale.ROOT);
            for (Movie m : candidates) {
                if (m.getGenre() != null && m.getGenre().toLowerCase(Locale.ROOT).contains(gl)) {
                    scoreMap.merge(m.getId(), 6.0, Double::sum);
                }
            }
        }

        for (Long id : favoritedIds) {
            if (scoreMap.containsKey(id)) scoreMap.merge(id, 10.0, Double::sum);
        }

        // 💡 核心：为偏好标签加分，彻底解决冷启动推荐
        if (user != null && StringUtils.hasText(user.getPreferenceTags())) {
            String[] tags = user.getPreferenceTags().split(",");
            for (Movie m : candidates) {
                if (m.getGenre() != null) {
                    String mg = m.getGenre().toLowerCase(Locale.ROOT);
                    for (String t : tags) {
                        if (mg.contains(t.trim().toLowerCase(Locale.ROOT))) {
                            scoreMap.merge(m.getId(), 15.0, Double::sum); // 极高的分值，确保排在首页最前面
                        }
                    }
                }
            }
        }
        for (Long id : historyIds) {
            if (scoreMap.containsKey(id)) scoreMap.merge(id, 5.0, Double::sum);
        }

// 负反馈降维打击：提取用户拉黑的电影，直接扣除极高的分数，并惩罚同类型的电影
        Set<String> dislikedGenres = new HashSet<>();
        for (Long id : dislikedIds) {
            if (scoreMap.containsKey(id)) {
                scoreMap.merge(id, -100.0, Double::sum); // 确保永远排在最后
            }
            // 提取被踩电影的类型
            Movie dm = movieService.getById(id);
            if (dm != null && dm.getGenre() != null) {
                for (String genreStr : dm.getGenre().split("[,，/]")) {
                    dislikedGenres.add(genreStr.trim().toLowerCase(Locale.ROOT));
                }
            }
        }

        // 如果候选池中的电影包含被踩过的类型，适度降权 (-2.0)
        if (!dislikedGenres.isEmpty()) {
            for (Movie m : candidates) {
                if (m.getGenre() != null) {
                    String mg = m.getGenre().toLowerCase(Locale.ROOT);
                    for (String dg : dislikedGenres) {
                        if (mg.contains(dg)) {
                            scoreMap.merge(m.getId(), -2.0, Double::sum);
                        }
                    }
                }
            }
        }

        for (int i = 0; i < vectorPool.size(); i++) {
            Movie m = vectorPool.get(i);
            double boost = (vectorPool.size() - i) * 0.35;
            if (scoreMap.containsKey(m.getId())) scoreMap.merge(m.getId(), boost, Double::sum);
        }

        // 6. 排序并返回前 limit 条
        return candidates.stream()
                .sorted(Comparator.comparingDouble((Movie m) -> scoreMap.getOrDefault(m.getId(), 0.0)).reversed())
                .limit(Math.max(1, limit))
                .collect(Collectors.toList());
    }

    private double baseScore(Movie m) {
        double s = m.getScore() != null ? m.getScore() : 0.0;
        return s * 0.35;
    }

    private double textMatchScore(Movie m, String[] tokens, String fullLower) {
        String hay = haystack(m).toLowerCase(Locale.ROOT);
        double score = 0.0;
        if (hay.contains(fullLower)) {
            score += 4.0;
        }
        for (String t : tokens) {
            if (t.length() >= 1 && hay.contains(t)) {
                score += 2.0;
            }
        }
        return score;
    }

    private String haystack(Movie m) {
        return String.join(" ",
                nz(m.getTitle()),
                nz(m.getDirector()),
                nz(m.getActors()),
                nz(m.getGenre()),
                nz(m.getDescription()),
                m.getYear() != null ? m.getYear().toString() : "");
    }

    private String nz(String s) {
        return s == null ? "" : s;
    }
}
