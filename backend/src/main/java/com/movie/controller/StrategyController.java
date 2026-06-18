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
        if (strategy.getStatus() == null) {
            strategy.setStatus(0);
        }
        return strategyService.save(strategy);
    }

    @PutMapping("/{id}")
    public boolean updateStrategy(@PathVariable Long id, @RequestBody RecommendStrategy strategy) {
        strategy.setId(id);
        return strategyService.updateById(strategy);
    }

    @DeleteMapping("/{id}")
    public boolean deleteStrategy(@PathVariable Long id) {
        return strategyService.removeById(id);
    }

    @PutMapping("/{id}/activate")
    public boolean activateStrategy(@PathVariable Long id) {
        return strategyService.activateStrategy(id);
    }

    @PutMapping("/{id}/deactivate")
    public boolean deactivateStrategy(@PathVariable Long id) {
        return strategyService.deactivateStrategy(id);
    }

    @PutMapping("/{id}/toggle")
    public boolean toggleStrategy(@PathVariable Long id) {
        return strategyService.toggleStrategy(id);
    }
}
