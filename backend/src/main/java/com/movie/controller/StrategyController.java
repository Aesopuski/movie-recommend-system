package com.movie.controller;

import com.movie.entity.RecommendStrategy;
import com.movie.service.RecommendStrategyService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/strategy")
public class StrategyController {

    @Autowired
    private RecommendStrategyService strategyService;

    @GetMapping
    public List<RecommendStrategy> getAllStrategies() {
        return strategyService.list();
    }

    @GetMapping("/active")
    public RecommendStrategy getActiveStrategy() {
        return strategyService.getDefaultStrategy();
    }

    @GetMapping("/{id}")
    public RecommendStrategy getStrategyById(@PathVariable Long id) {
        return strategyService.getById(id);
    }

    @PostMapping
    public boolean addStrategy(@RequestBody RecommendStrategy strategy) {
        return strategyService.save(strategy);
    }

    @PutMapping("/{id}")
    public boolean updateStrategy(@RequestBody RecommendStrategy strategy) {
        return strategyService.updateById(strategy);
    }

    @DeleteMapping("/{id}")
    public boolean deleteStrategy(@PathVariable Long id) {
        return strategyService.removeById(id);
    }

    @PutMapping("/{id}/activate")
    public boolean activateStrategy(@PathVariable Long id) {
        List<RecommendStrategy> strategies = strategyService.list();
        for (RecommendStrategy s : strategies) {
            s.setStatus(0);
            strategyService.updateById(s);
        }
        RecommendStrategy strategy = strategyService.getById(id);
        if (strategy != null) {
            strategy.setStatus(1);
            return strategyService.updateById(strategy);
        }
        return false;
    }
}