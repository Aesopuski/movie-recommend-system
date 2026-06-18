package com.movie.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.movie.entity.Movie;
import com.movie.entity.UserHistory;
import com.movie.service.MovieService;
import com.movie.mapper.UserHistoryMapper;
import com.movie.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.stream.Collectors;

import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.connection.RedisConnection;

@RestController
@RequestMapping("/api/stats")
public class StatisticsController {

    @Autowired private MovieService movieService;
    @Autowired private UserHistoryMapper historyMapper;
    @Autowired private UserService userService;
    
    @Autowired(required = false)
    private RedisConnectionFactory redisConnectionFactory;

    // ================= 1. 管理员：系统与缓存监控 =================

    @GetMapping("/system")
    public Map<String, Object> getSystemStats() {
        Map<String, Object> res = new HashMap<>();
        try {
            if (redisConnectionFactory != null) {
                RedisConnection connection = redisConnectionFactory.getConnection();
                Properties info = connection.info("memory");
                Properties stats = connection.info("stats");
                
                res.put("redis_memory_used_human", info.getProperty("used_memory_human"));
                res.put("redis_hits", stats.getProperty("keyspace_hits"));
                res.put("redis_misses", stats.getProperty("keyspace_misses"));
                connection.close();
            } else {
                res.put("redis_memory_used_human", "N/A");
                res.put("redis_hits", "0");
                res.put("redis_misses", "0");
            }
            
            Runtime runtime = Runtime.getRuntime();
            res.put("jvm_used_mb", (runtime.totalMemory() - runtime.freeMemory()) / 1024 / 1024);
            res.put("jvm_total_mb", runtime.totalMemory() / 1024 / 1024);
            res.put("success", true);
        } catch (Exception e) {
            res.put("success", false);
            res.put("message", "获取监控数据失败：" + e.getMessage());
        }
        return res;
    }

    // ================= 2. 管理员：全局大盘统计 =================

    @GetMapping("/global/genre")
    public List<Map<String, Object>> getGlobalGenreStats() {
        List<Movie> movies = movieService.list();
        return calculateGenreStats(movies);
    }

    @GetMapping("/global/score")
    public List<Map<String, Object>> getGlobalScoreStats() {
        List<Movie> movies = movieService.list(new QueryWrapper<Movie>().isNotNull("score"));
        return calculateScoreStats(movies);
    }

    // ================= 2. 用户：个人画像统计 =================

    @GetMapping("/personal/genre")
    public List<Map<String, Object>> getPersonalGenreStats(Authentication auth) {
        List<Movie> myMovies = getMoviesByUserActions(auth);
        return calculateGenreStats(myMovies);
    }

    @GetMapping("/personal/score")
    public List<Map<String, Object>> getPersonalScoreStats(Authentication auth) {
        List<Movie> myMovies = getMoviesByUserActions(auth);
        return calculateScoreStats(myMovies);
    }

    // ================= 💡 内部逻辑抽离 (复用代码) =================

    private List<Movie> getMoviesByUserActions(Authentication auth) {
        if (auth == null) return new ArrayList<>();
        com.movie.entity.User user = userService.getUserByUsername(auth.getName());

        // 只统计“看过”或“收藏”的，排除“不喜欢”的
        QueryWrapper<UserHistory> qw = new QueryWrapper<>();
        qw.eq("user_id", user.getId()).and(i -> i.eq("is_dislike", 0).or().isNull("is_dislike"));

        List<Long> ids = historyMapper.selectList(qw).stream()
                .map(UserHistory::getMovieId).distinct().collect(Collectors.toList());

        return ids.isEmpty() ? new ArrayList<>() : movieService.listByIds(ids);
    }

    private List<Map<String, Object>> calculateGenreStats(List<Movie> movies) {
        Map<String, Integer> genreCount = new HashMap<>();
        for (Movie m : movies) {
            if (m.getGenre() != null) {
                for (String g : m.getGenre().split("[,，/]")) {
                    String clean = g.trim();
                    if (!clean.isEmpty()) genreCount.put(clean, genreCount.getOrDefault(clean, 0) + 1);
                }
            }
        }
        List<Map<String, Object>> res = new ArrayList<>();
        genreCount.forEach((k, v) -> { Map<String, Object> m = new HashMap<>(); m.put("name", k); m.put("value", v); res.add(m); });
        res.sort((a, b) -> (Integer) b.get("value") - (Integer) a.get("value"));
        return res.size() > 8 ? res.subList(0, 8) : res;
    }

    private List<Map<String, Object>> calculateScoreStats(List<Movie> movies) {
        int[] counts = new int[5];
        for (Movie m : movies) {
            double s = m.getScore();
            if (s >= 9.0) counts[4]++; else if (s >= 8.0) counts[3]++; else if (s >= 7.0) counts[2]++; else if (s >= 6.0) counts[1]++; else counts[0]++;
        }
        String[] labels = {"6分以下", "6-7分", "7-8分", "8-9分", "9分以上"};
        List<Map<String, Object>> res = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            Map<String, Object> map = new HashMap<>();
            map.put("scoreLevel", labels[i]); map.put("count", counts[i]); res.add(map);
        }
        return res;
    }
}