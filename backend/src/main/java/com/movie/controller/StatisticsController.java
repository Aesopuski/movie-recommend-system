package com.movie.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.movie.entity.Movie;
import com.movie.mapper.MovieMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.*;

@RestController
@RequestMapping("/api/stats")
public class StatisticsController {

    @Autowired
    private MovieMapper movieMapper;

    /**
     * 统计电影分类分布 (用于饼图)
     */
    @GetMapping("/genre")
    public List<Map<String, Object>> getGenreStats() {
        QueryWrapper<Movie> wrapper = new QueryWrapper<>();
        // 统计各个 genre 的数量
        wrapper.select("genre as name", "count(*) as value")
                .groupBy("genre");
        return movieMapper.selectMaps(wrapper);
    }

    /**
     * 统计评分区间分布 (用于柱状图)
     * 将 8.1, 8.5 等统一归类为 8分段
     */
    @GetMapping("/score")
    public List<Map<String, Object>> getScoreStats() {
        QueryWrapper<Movie> wrapper = new QueryWrapper<>();
        // FLOOR(score) 将评分向下取整，例如 9.7 变成 9
        wrapper.select("FLOOR(score) as scoreLevel", "count(*) as count")
                .groupBy("scoreLevel")
                .orderByAsc("scoreLevel");
        return movieMapper.selectMaps(wrapper);
    }
}