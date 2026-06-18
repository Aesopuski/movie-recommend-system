package com.movie.service;

import com.movie.entity.Movie;
import com.movie.entity.RecommendStrategy;
import com.movie.mapper.RecommendStrategyMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;
import org.springframework.beans.factory.annotation.Qualifier;

@Service
public class RagService {

    @Autowired
    private VectorStoreService vectorStoreService;

    @Autowired
    private DifyService difyService;

    @Autowired
    private MovieService movieService;

    @Autowired
    private RecommendStrategyMapper strategyMapper;
    @Autowired private UserService userService;
    @Autowired private com.movie.mapper.UserHistoryMapper historyMapper;
    @Autowired private com.movie.mapper.MovieMapper movieMapper;

    @Autowired
    @Qualifier("aiChatExecutor")
    private Executor executor;

    /**
     * Dynamic RAG Architecture - Main entry point
     * Combines vector search with LLM for intelligent movie recommendations
     */
    public SseEmitter ragChat(String message, String sessionId) {
        String username = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication().getName();
        SseEmitter emitter = new SseEmitter(300000L);

        executor.execute(() -> {
            try {
                // 1. Vector Search - Find similar movies based on user query
                List<Movie> similarMovies = buildCandidatePool(message, 20);

                // 💡 物理过滤拉黑电影
                List<Long> blackListIds = getBlacklistIds(username);
                List<Movie> filteredMovies = similarMovies.stream()
                        .filter(m -> !blackListIds.contains(m.getId()))
                        .collect(java.util.stream.Collectors.toList());
                if (filteredMovies.isEmpty()) {
                    filteredMovies = movieService.findRelatedMoviesFromDatabase(message, 20).stream()
                            .filter(m -> !blackListIds.contains(m.getId()))
                            .collect(java.util.stream.Collectors.toList());
                }

                // 2. Get active recommendation strategy
                RecommendStrategy strategy = getActiveStrategy();

                // 3. Build context from vector search results
                StringBuilder contextBuilder = new StringBuilder();
                contextBuilder.append("\n\n【系统召回的候选电影池（Milvus 向量优先，MySQL 文本/类型兜底）】：\n");

                for (Movie m : filteredMovies) {
                    contextBuilder.append(String.format("- 《%s》(评分:%.1f, 年份:%d, 类型:%s)\n",
                            m.getTitle(), m.getScore(), m.getYear(), m.getGenre()));
                    if (m.getDescription() != null && !m.getDescription().isEmpty()) {
                        contextBuilder.append("  简介: ").append(m.getDescription().substring(0, Math.min(m.getDescription().length(), 100))).append("...\n");
                    }
                }
                if (filteredMovies.isEmpty()) {
                    contextBuilder.append("当前没有召回到可用候选，请提示用户换一个更具体的片名、类型或导演，并提醒管理员检查 Milvus 候选池同步状态。\n");
                }
                String blacklistInstruction = getBlacklistInstruction(username);
                // 把黑名单拼接到原有的消息后面
                String finalMessage = message + blacklistInstruction;
                // 4. Build inputs for LLM
                String baseRule = "你是一个专业的电影推荐助手。请务必结合用户的提问，优先从下面【系统召回的候选电影池】中挑选6-8部合适的电影进行推荐，并给出具体推荐理由。评分达到当前策略最低分的电影都算高分候选，不要只挑9.0分以上。候选池不足6部时全部列出；候选池为空时不要编造片库数据，请说明需要同步候选池或换更明确的检索条件。";

                // 5. Send to Dify for final response
                String llmResponse = difyService.sendChatWithRagContext(finalMessage, contextBuilder.toString(), baseRule, strategy, sessionId, username);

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
        String username = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication().getName();
        SseEmitter emitter = new SseEmitter(300000L);

        executor.execute(() -> {
            try {
                // 1. Vector Search - Find similar movies based on user query
                List<Movie> similarMovies = buildCandidatePool(message, 20);

                // 💡 物理过滤拉黑电影
                List<Long> blackListIds = getBlacklistIds(username);
                List<Movie> filteredMovies = similarMovies.stream()
                        .filter(m -> !blackListIds.contains(m.getId()))
                        .collect(java.util.stream.Collectors.toList());
                if (filteredMovies.isEmpty()) {
                    filteredMovies = movieService.findRelatedMoviesFromDatabase(message, 20).stream()
                            .filter(m -> !blackListIds.contains(m.getId()))
                            .collect(java.util.stream.Collectors.toList());
                }

                // 2. Get active recommendation strategy
                RecommendStrategy strategy = getActiveStrategy();

                // 3. Build context from vector search results
                StringBuilder contextBuilder = new StringBuilder();
                contextBuilder.append("\n\n【系统召回的候选电影池（Milvus 向量优先，MySQL 文本/类型兜底）】：\n");

                for (Movie m : filteredMovies) {
                    contextBuilder.append(String.format("- 《%s》(评分:%.1f, 年份:%d, 类型:%s)\n",
                            m.getTitle(), m.getScore(), m.getYear(), m.getGenre()));
                    if (m.getDescription() != null && !m.getDescription().isEmpty()) {
                        contextBuilder.append("  简介: ").append(m.getDescription().substring(0, Math.min(m.getDescription().length(), 100))).append("...\n");
                    }
                }
                if (filteredMovies.isEmpty()) {
                    contextBuilder.append("当前没有召回到可用候选，请提示用户换一个更具体的片名、类型或导演，并提醒管理员检查 Milvus 候选池同步状态。\n");
                }
                String blacklistInstruction = getBlacklistInstruction(username);
                // 把黑名单拼接到原有的消息后面
                String finalMessage = message + blacklistInstruction;

                // 4. Build inputs for LLM
                String baseRule = "你是一个专业的电影推荐助手。请务必结合用户的提问，优先从下面【系统召回的候选电影池】中挑选6-8部合适的电影进行推荐，并给出具体推荐理由。评分达到当前策略最低分的电影都算高分候选，不要只挑9.0分以上。候选池不足6部时全部列出；候选池为空时不要编造片库数据，请说明需要同步候选池或换更明确的检索条件。";

                // 5. Stream response from Dify
                difyService.streamChatWithRagContext(finalMessage, contextBuilder.toString(), baseRule, strategy, sessionId, emitter, username);
            } catch (Exception e) {
                emitter.completeWithError(e);
            }
        });
        return emitter;
    }

    private List<Long> getBlacklistIds(String username) {
        try {
            com.movie.entity.User user = userService.getUserByUsername(username);
            if (user == null) return java.util.List.of();
            com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<com.movie.entity.UserHistory> w = new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<>();
            w.eq("user_id", user.getId()).eq("is_dislike", 1);
            List<com.movie.entity.UserHistory> dislikes = historyMapper.selectList(w);
            return dislikes.stream().map(com.movie.entity.UserHistory::getMovieId).collect(java.util.stream.Collectors.toList());
        } catch (Exception e) {
            return java.util.List.of();
        }
    }

    private List<Movie> buildCandidatePool(String message, int limit) {
        Map<Long, Movie> merged = new LinkedHashMap<>();

        // MySQL 结构化候选优先兜住“手动 INSERT 但尚未同步 Milvus”的电影。
        for (Movie movie : movieService.findRelatedMoviesFromDatabase(message, limit)) {
            merged.putIfAbsent(movie.getId(), movie);
        }
        for (Movie movie : vectorStoreService.searchSimilarMovies(message, limit)) {
            merged.putIfAbsent(movie.getId(), movie);
        }

        return merged.values().stream()
                .limit(Math.max(1, limit))
                .toList();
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

    private String getBlacklistInstruction(String username) {
        try {
            com.movie.entity.User user = userService.getUserByUsername(username);
            if (user == null) return "";
            com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<com.movie.entity.UserHistory> w = new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<>();
            w.eq("user_id", user.getId()).eq("is_dislike", 1);
            List<com.movie.entity.UserHistory> dislikes = historyMapper.selectList(w);
            if (dislikes.isEmpty()) return "";

            List<Long> ids = dislikes.stream().map(com.movie.entity.UserHistory::getMovieId).toList();
            List<Movie> blackMovies = movieMapper.selectBatchIds(ids);
            String titles = blackMovies.stream().map(Movie::getTitle).collect(java.util.stream.Collectors.joining("、"));
            return "\n\n【系统内部指令】：该用户明确表示不喜欢电影《" + titles + "》。请推荐时绝对避开这些电影及其相似风格！";
        } catch (Exception e) { return ""; }
    }
}
