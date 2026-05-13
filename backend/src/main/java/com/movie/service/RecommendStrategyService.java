package com.movie.service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.movie.entity.RecommendStrategy;
import com.movie.mapper.RecommendStrategyMapper;
import org.springframework.stereotype.Service;

@Service
public class RecommendStrategyService extends ServiceImpl<RecommendStrategyMapper, RecommendStrategy> {

    public RecommendStrategy getActiveStrategy() {
        return this.lambdaQuery()
                .eq(RecommendStrategy::getStatus, 1)
                .one();
    }

    public RecommendStrategy getDefaultStrategy() {
        RecommendStrategy strategy = getActiveStrategy();
        if (strategy == null) {
            strategy = new RecommendStrategy();
            strategy.setId(1L);
            strategy.setName("默认策略");
            strategy.setMinScore(8.0);
            strategy.setYearPreference("all");
            strategy.setGenrePreference("all");
            strategy.setStatus(1);
        }
        return strategy;
    }
}