package com.movie.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.movie.entity.Movie;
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

    public List<Movie> recommend(String keyword, String genre, Long userId, int limit) {
        List<Movie> all = movieService.getAllMovies();
        if (all.isEmpty()) {
            return List.of();
        }

        Set<Long> favoritedIds = new HashSet<>();
        Set<Long> historyIds = new HashSet<>();
        if (userId != null) {
            for (UserFavorite f : userFavoriteMapper.selectList(
                    new QueryWrapper<UserFavorite>().eq("user_id", userId))) {
                favoritedIds.add(f.getMovieId());
            }
            for (UserHistory h : userHistoryMapper.selectList(
                    new QueryWrapper<UserHistory>().eq("user_id", userId))) {
                historyIds.add(h.getMovieId());
            }
        }

        String q = StringUtils.hasText(keyword) ? keyword.trim() : "";
        String g = StringUtils.hasText(genre) ? genre.trim() : "";

        List<Movie> vectorPool = Collections.emptyList();
        if (vectorStoreService.isVectorSearchAvailable() && StringUtils.hasText(q)) {
            vectorPool = vectorStoreService.searchSimilarMovies(q, Math.min(40, all.size()));
        }

        Map<Long, Double> scoreMap = new HashMap<>();
        for (Movie m : all) {
            scoreMap.put(m.getId(), baseScore(m));
        }

        if (StringUtils.hasText(q)) {
            String lower = q.toLowerCase(Locale.ROOT);
            String[] tokens = lower.split("\\s+");
            for (Movie m : all) {
                double extra = textMatchScore(m, tokens, lower);
                scoreMap.merge(m.getId(), extra, Double::sum);
            }
        }

        if (StringUtils.hasText(g)) {
            String gl = g.toLowerCase(Locale.ROOT);
            for (Movie m : all) {
                if (m.getGenre() != null && m.getGenre().toLowerCase(Locale.ROOT).contains(gl)) {
                    scoreMap.merge(m.getId(), 6.0, Double::sum);
                }
            }
        }

        for (Long id : favoritedIds) {
            scoreMap.merge(id, 10.0, Double::sum);
        }
        for (Long id : historyIds) {
            scoreMap.merge(id, 5.0, Double::sum);
        }

        for (int i = 0; i < vectorPool.size(); i++) {
            Movie m = vectorPool.get(i);
            double boost = (vectorPool.size() - i) * 0.35;
            scoreMap.merge(m.getId(), boost, Double::sum);
        }

        return all.stream()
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
