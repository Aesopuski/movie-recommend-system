package com.movie.algorithm;

import com.movie.entity.Movie;
import com.movie.entity.User;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

@Component
public class RecommendEngine {

    /**
     * 基于用户画像的内容召回算法 (Content-Based Recall)
     * 工作量体现：特征匹配 + 评分加权排序
     */
    public List<Movie> recall(User currentUser, List<Movie> allMovies, int limit) {
        if (currentUser.getPreferenceTags() == null || currentUser.getPreferenceTags().isEmpty()) {
            // 如果用户没标签，直接返回高分电影（冷启动处理）
            return allMovies.stream()
                    .sorted((m1, m2) -> Double.compare(m2.getScore(), m1.getScore()))
                    .limit(limit)
                    .collect(Collectors.toList());
        }

        // 1. 解析用户偏好
        Set<String> userTags = new HashSet<>(Arrays.asList(currentUser.getPreferenceTags().split(",")));

        // 2. 计算每部电影的匹配度得分 (算法核心逻辑)
        Map<Movie, Double> movieScores = new HashMap<>();
        for (Movie movie : allMovies) {
            double matchScore = 0.0;
            if (movie.getGenre() != null) {
                Set<String> movieTags = new HashSet<>(Arrays.asList(movie.getGenre().split(",")));
                // 计算交集，匹配中一个标签加 10 分
                Set<String> intersection = new HashSet<>(userTags);
                intersection.retainAll(movieTags);
                matchScore += intersection.size() * 10.0;
            }
            // 结合电影本身质量得分（例如 8.5分的电影加 8.5分）
            matchScore += (movie.getScore() != null ? movie.getScore() : 0.0);

            movieScores.put(movie, matchScore);
        }

        // 3. 根据综合得分降序排序，选出 Top N（召回结果）
        return movieScores.entrySet().stream()
                .sorted((e1, e2) -> Double.compare(e2.getValue(), e1.getValue()))
                .map(Map.Entry::getKey)
                .limit(limit)
                .collect(Collectors.toList());
    }
}
