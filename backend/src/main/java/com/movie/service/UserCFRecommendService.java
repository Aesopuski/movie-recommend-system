package com.movie.service;

import com.movie.entity.Movie;
import com.movie.mapper.MovieMapper; // 假设你有这些 Mapper
// import com.movie.mapper.FavoriteMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class UserCFRecommendService {

    @Autowired
    private MovieMapper movieMapper;

    // 这里假设你有一个获取用户收藏记录的 Service 或 Mapper
    // @Autowired
    // private FavoriteService favoriteService;

    /**
     * 核心算法：基于用户的协同过滤推荐
     * @param currentUserId 当前登录用户
     * @param limit 推荐数量
     * @return 推荐电影列表
     */
    public List<Movie> recommendByUserCF(Long currentUserId, int limit) {

        // 步骤 1：获取所有用户的收藏数据 (实际项目中应该从数据库表里查)
        // 数据结构：Map<用户ID, Set<收藏的电影ID>>
        Map<Long, Set<Long>> userFavoritesMap = getAllUserFavoritesFromDB();

        Set<Long> myFavorites = userFavoritesMap.getOrDefault(currentUserId, new HashSet<>());

        // 如果当前用户没收藏过任何电影（冷启动），直接返回空，交由兜底策略（如热门电影）处理
        if (myFavorites.isEmpty()) {
            return new ArrayList<>();
        }

        // 步骤 2：计算当前用户与其他用户的相似度 (Jaccard 杰卡德相似度)
        // 数据结构：Map<其他用户ID, 相似度得分>
        Map<Long, Double> userSimilarityMap = new HashMap<>();

        for (Map.Entry<Long, Set<Long>> entry : userFavoritesMap.entrySet()) {
            Long otherUserId = entry.getKey();
            Set<Long> otherFavorites = entry.getValue();

            if (otherUserId.equals(currentUserId) || otherFavorites.isEmpty()) {
                continue; // 排除自己和没有收藏的人
            }

            // 计算交集（我们共同喜欢的电影数量）
            Set<Long> intersection = new HashSet<>(myFavorites);
            intersection.retainAll(otherFavorites);

            // 计算并集（我们总共喜欢的电影数量去重）
            Set<Long> union = new HashSet<>(myFavorites);
            union.addAll(otherFavorites);

            // Jaccard 相似度公式：交集大小 / 并集大小
            double similarity = (double) intersection.size() / union.size();
            if (similarity > 0) {
                userSimilarityMap.put(otherUserId, similarity);
            }
        }

        // 步骤 3：根据相似度，找出其他用户喜欢但我没看过的电影，并进行加权打分
        // 数据结构：Map<待推荐的电影ID, 推荐总得分>
        Map<Long, Double> movieRecommendScores = new HashMap<>();

        for (Map.Entry<Long, Double> simEntry : userSimilarityMap.entrySet()) {
            Long similarUserId = simEntry.getKey();
            Double similarityScore = simEntry.getValue();

            Set<Long> similarUserFavorites = userFavoritesMap.get(similarUserId);
            for (Long movieId : similarUserFavorites) {
                // 如果这部电影我还没收藏过，就把它加入推荐候选池
                if (!myFavorites.contains(movieId)) {
                    // 累加推荐得分：如果有多个相似用户都喜欢这部电影，它的得分会非常高
                    movieRecommendScores.put(movieId,
                            movieRecommendScores.getOrDefault(movieId, 0.0) + similarityScore);
                }
            }
        }

        // 步骤 4：按照得分从高到低排序，截取 Top N
        List<Long> recommendMovieIds = movieRecommendScores.entrySet().stream()
                .sorted(Map.Entry.<Long, Double>comparingByValue().reversed())
                .limit(limit)
                .map(Map.Entry::getKey)
                .collect(Collectors.toList());

        if (recommendMovieIds.isEmpty()) return new ArrayList<>();

        // 步骤 5：去数据库查出这批电影的完整信息返回
        return movieMapper.selectBatchIds(recommendMovieIds);
    }

    /**
     * 模拟从数据库获取所有用户的收藏记录
     * 答辩前，你需要把这里替换成真实的 SQL 查询：SELECT user_id, movie_id FROM user_favorite
     */
    private Map<Long, Set<Long>> getAllUserFavoritesFromDB() {
        // 伪代码：实际请调用 favoriteMapper 获取
        Map<Long, Set<Long>> mockData = new HashMap<>();
        // mockData.put(1L, new HashSet<>(Arrays.asList(101L, 102L, 103L)));
        return mockData;
    }
}
