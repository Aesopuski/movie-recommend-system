package com.movie.service;

import com.movie.entity.Movie;
import com.movie.entity.RecommendStrategy;
import com.movie.mapper.RecommendStrategyMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Service
public class RagService {

    @Autowired
    private VectorStoreService vectorStoreService;

    @Autowired
    private DifyService difyService;

    @Autowired
    private RecommendStrategyMapper strategyMapper;

    private final ExecutorService executor = Executors.newCachedThreadPool();

    /**
     * Dynamic RAG Architecture - Main entry point
     * Combines vector search with LLM for intelligent movie recommendations
     */
    public SseEmitter ragChat(String message, String sessionId) {
        SseEmitter emitter = new SseEmitter(300000L);

        executor.execute(() -> {
            try {
                // 1. Vector Search - Find similar movies based on user query
                List<Movie> similarMovies = vectorStoreService.searchSimilarMovies(message, 10);

                // 2. Get active recommendation strategy
                RecommendStrategy strategy = getActiveStrategy();

                // 3. Build context from vector search results
                StringBuilder contextBuilder = new StringBuilder();
                contextBuilder.append("\n\n【基于向量检索的候选电影池】：\n");

                for (Movie m : similarMovies) {
                    contextBuilder.append(String.format("- 《%s》(评分:%.1f, 年份:%d, 类型:%s)\n",
                            m.getTitle(), m.getScore(), m.getYear(), m.getGenre()));
                    if (m.getDescription() != null && !m.getDescription().isEmpty()) {
                        contextBuilder.append("  简介: ").append(m.getDescription().substring(0, Math.min(m.getDescription().length(), 100))).append("...\n");
                    }
                }

                // 4. Build inputs for LLM
                String baseRule = "你是一个专业的电影推荐助手。请务必结合用户的提问，优先从下面【基于向量检索的候选电影池】中挑选2-3部最合适的电影进行推荐，并给出极具感染力的推荐理由。如果候选池里都不符合，你再自己补充。";

                // 5. Send to Dify for final response
                String llmResponse = difyService.sendChatWithRagContext(message, contextBuilder.toString(), baseRule, strategy, sessionId);

                emitter.send(SseEmitter.event()
                        .name("message")
                        .data(llmResponse));
                emitter.complete();
            } catch (Exception e) {
                emitter.completeWithError(e);
            }
        });

        return emitter;
    }

    /**
     * Stream version of RAG chat for real-time response
     */
    public SseEmitter ragChatStream(String message, String sessionId) {
        SseEmitter emitter = new SseEmitter(300000L);

        executor.execute(() -> {
            try {
                // 1. Vector Search - Find similar movies based on user query
                List<Movie> similarMovies = vectorStoreService.searchSimilarMovies(message, 10);

                // 2. Get active recommendation strategy
                RecommendStrategy strategy = getActiveStrategy();

                // 3. Build context from vector search results
                StringBuilder contextBuilder = new StringBuilder();
                contextBuilder.append("\n\n【基于向量检索的候选电影池】：\n");

                for (Movie m : similarMovies) {
                    contextBuilder.append(String.format("- 《%s》(评分:%.1f, 年份:%d, 类型:%s)\n",
                            m.getTitle(), m.getScore(), m.getYear(), m.getGenre()));
                    if (m.getDescription() != null && !m.getDescription().isEmpty()) {
                        contextBuilder.append("  简介: ").append(m.getDescription().substring(0, Math.min(m.getDescription().length(), 100))).append("...\n");
                    }
                }

                // 4. Build inputs for LLM
                String baseRule = "你是一个专业的电影推荐助手。请务必结合用户的提问，优先从下面【基于向量检索的候选电影池】中挑选2-3部最合适的电影进行推荐，并给出极具感染力的推荐理由。";

                // 5. Stream response from Dify
                difyService.streamChatWithRagContext(message, contextBuilder.toString(), baseRule, strategy, sessionId, emitter);
            } catch (Exception e) {
                emitter.completeWithError(e);
            }
        });

        return emitter;
    }

    private RecommendStrategy getActiveStrategy() {
        return strategyMapper.selectList(null).stream()
                .filter(s -> s.getStatus() != null && s.getStatus() == 1)
                .findFirst()
                .orElseGet(() -> {
                    RecommendStrategy defaultStrategy = new RecommendStrategy();
                    defaultStrategy.setMinScore(8.0);
                    defaultStrategy.setYearPreference("all");
                    defaultStrategy.setGenrePreference("all");
                    return defaultStrategy;
                });
    }

    /**
     * Sync movies to vector store - for manual trigger
     */
    public void syncMoviesToVectorStore() {
        vectorStoreService.syncAllMoviesToVectorStore();
    }

    /**
     * Sync single movie to vector store
     */
    public void syncMovieToVectorStore(Movie movie) {
        vectorStoreService.upsertMovieToVectorStore(movie);
    }
}