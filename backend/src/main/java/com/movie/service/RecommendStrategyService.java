package com.movie.service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.movie.entity.RecommendStrategy;
import com.movie.mapper.RecommendStrategyMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RecommendStrategyService extends ServiceImpl<RecommendStrategyMapper, RecommendStrategy> {

    public RecommendStrategy getActiveStrategy() {
        return this.lambdaQuery()
                .eq(RecommendStrategy::getStatus, 1)
                .orderByAsc(RecommendStrategy::getId)
                .last("LIMIT 1")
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

    @Transactional
    public boolean activateStrategy(Long id) {
        RecommendStrategy strategy = this.getById(id);
        if (strategy == null) {
            return false;
        }

        this.lambdaUpdate()
                .set(RecommendStrategy::getStatus, 0)
                .isNotNull(RecommendStrategy::getId)
                .update();

        strategy.setStatus(1);
        return this.updateById(strategy);
    }

    @Transactional
    public boolean deactivateStrategy(Long id) {
        RecommendStrategy strategy = this.getById(id);
        if (strategy == null) {
            return false;
        }

        strategy.setStatus(0);
        return this.updateById(strategy);
    }

    @Transactional
    public boolean toggleStrategy(Long id) {
        RecommendStrategy strategy = this.getById(id);
        if (strategy == null) {
            return false;
        }

        if (strategy.getStatus() != null && strategy.getStatus() == 1) {
            return deactivateStrategy(id);
        }
        return activateStrategy(id);
    }
}
