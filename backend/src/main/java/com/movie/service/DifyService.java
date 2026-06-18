package com.movie.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.movie.entity.Movie;
import com.movie.entity.RecommendStrategy;
import com.movie.mapper.RecommendStrategyMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;
import org.springframework.beans.factory.annotation.Qualifier;

@Service
public class DifyService {

    @Value("${dify.api-key:}")
    private String difyApiKey;

    @Value("${dify.base-url}")
    private String difyBaseUrl;

    @Autowired
    private RecommendStrategyMapper strategyMapper;

    @Autowired
    private MovieService movieService;
    @Autowired
    private UserService userService;
    @Autowired
    private com.movie.mapper.UserHistoryMapper historyMapper;
    @Autowired
    private com.movie.mapper.MovieMapper movieMapper;

    @Autowired
    @Qualifier("aiChatExecutor")
    private Executor executor;

    public SseEmitter chat(String message, String sessionId) {
        String username = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication().getName();
        SseEmitter emitter = new SseEmitter(300000L);
        executor.execute(() -> {
            try {
                RecommendStrategy strategy = getActiveStrategy();
                List<Movie> candidateMovies = buildCandidateMovies(message, username, 30);
                String fullQuery = buildInputs(message, strategy, buildCandidateContext(candidateMovies));
                String response = sendChatMessage(fullQuery, sessionId, message, username);
                emitter.send(SseEmitter.event().name("message").data(response));
                emitter.complete();
            } catch (Exception e) {
                emitter.completeWithError(e);
            }
        });
        return emitter;
    }

    public SseEmitter chatStream(String message, String sessionId) {
        String username = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication().getName();
        SseEmitter emitter = new SseEmitter(300000L);
        executor.execute(() -> {
            try {
                if (difyApiKey == null || difyApiKey.isBlank()) {
                    emitter.send(SseEmitter.event().data("未配置 DIFY_API_KEY 环境变量，无法连接 Dify。"));
                    emitter.complete();
                    return;
                }
                RecommendStrategy strategy = getActiveStrategy();
                List<Movie> candidateMovies = buildCandidateMovies(message, username, 30);
                String blacklistInstruction = getBlacklistInstruction(username);
                String finalMessage = message + blacklistInstruction;
                String fullQuery = buildInputs(finalMessage, strategy, buildCandidateContext(candidateMovies));
                streamChatMessage(fullQuery, sessionId, finalMessage, emitter, username);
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

    private String buildInputs(String message, RecommendStrategy strategy, String candidateContext) {
        String minScore = strategy != null && strategy.getMinScore() != null
                ? strategy.getMinScore().toString()
                : "8.5";
        String baseRule = "你是一个专业的电影推荐助手。下面【系统内部召回的候选电影池】来自当前 MySQL 片库，并已按用户问题做片名、类型和高分兜底召回。当前高分推荐最低评分是 " + minScore + " 分：评分大于等于 " + minScore + " 的影片都算高分候选，包括 8.5-8.9 分，不要只挑 9.0 分以上。请以候选池为准回答：如果用户问候选池里是否有某部/某类影片，只要候选池标题、导演或类型匹配就直接说明有，并列出片名；如果用户要推荐，默认从候选池推荐 6-8 部，候选不足时全部列出，每部给一句具体理由。不要声称候选池没有已经列出的电影。";
        return baseRule + candidateContext + "\n\n用户的问题是：" + message;
    }

    // ================= 核心修复区域：补齐 inputs 参数，修复记忆 BUG =================

    private String getDifyUser(String username) {
        if (username != null && !username.isBlank() && !username.equals("anonymousUser")) {
            return username;
        }
        return "default-user";
    }

    private List<Long> getBlacklistIds(String username) {
        try {
            com.movie.entity.User user = userService.getUserByUsername(username);
            if (user == null) return java.util.List.of();
            com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<com.movie.entity.UserHistory> w = new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<>();
            w.eq("user_id", user.getId()).eq("is_dislike", 1);
            java.util.List<com.movie.entity.UserHistory> dislikes = historyMapper.selectList(w);
            return dislikes.stream().map(com.movie.entity.UserHistory::getMovieId).collect(java.util.stream.Collectors.toList());
        } catch (Exception e) {
            return java.util.List.of();
        }
    }

    private List<Movie> buildCandidateMovies(String message, String username, int limit) {
        Map<Long, Movie> candidates = new LinkedHashMap<>();
        for (Movie movie : movieService.findRelatedMoviesFromDatabase(message, limit)) {
            candidates.putIfAbsent(movie.getId(), movie);
        }
        if (candidates.isEmpty()) {
            for (Movie movie : movieService.getRecommendedMovies(limit)) {
                candidates.putIfAbsent(movie.getId(), movie);
            }
        } else if (candidates.size() < limit) {
            for (Movie movie : movieService.getRecommendedMovies(limit)) {
                candidates.putIfAbsent(movie.getId(), movie);
                if (candidates.size() >= limit) {
                    break;
                }
            }
        }

        List<Long> blackListIds = getBlacklistIds(username);
        return candidates.values().stream()
                .filter(m -> !blackListIds.contains(m.getId()))
                .limit(Math.max(1, limit))
                .collect(java.util.stream.Collectors.toList());
    }

    private String buildCandidateContext(List<Movie> candidateMovies) {
        StringBuilder contextBuilder = new StringBuilder();
        contextBuilder.append("\n\n【系统内部召回的候选电影池】：\n");
        if (candidateMovies == null || candidateMovies.isEmpty()) {
            contextBuilder.append("当前没有召回到可用电影。\n");
            return contextBuilder.toString();
        }
        for (Movie m : candidateMovies) {
            contextBuilder.append(String.format("- 《%s》(评分:%s, 年份:%s, 类型:%s, 导演:%s)\n",
                    nz(m.getTitle()),
                    m.getScore() != null ? String.format("%.1f", m.getScore()) : "暂无",
                    m.getYear() != null ? m.getYear().toString() : "未知",
                    nz(m.getGenre()),
                    nz(m.getDirector())));
            if (m.getDescription() != null && !m.getDescription().isBlank()) {
                contextBuilder.append("  简介: ")
                        .append(m.getDescription(), 0, Math.min(m.getDescription().length(), 100))
                        .append("...\n");
            }
        }
        return contextBuilder.toString();
    }

    private String nz(String value) {
        return value == null || value.isBlank() ? "未知" : value;
    }

    private String sendChatMessage(String fullQuery, String sessionId, String userQuery, String username) {
        try {
            URL url = new URL(difyBaseUrl + "/chat-messages");
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Authorization", "Bearer " + difyApiKey);
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setDoOutput(true);

            Map<String, Object> requestBody = new HashMap<>();
            requestBody.put("query", fullQuery);

            // 💡 修复1：顺从 Dify，把 userQuery 塞进 inputs 里
            Map<String, Object> inputsMap = new HashMap<>();
            inputsMap.put("query", userQuery);
            inputsMap.put("rule", "你是一个专业的电影推荐助手");
            inputsMap.put("year_preference", "all");
            requestBody.put("inputs", inputsMap);

            requestBody.put("response_mode", "blocking");
            if (sessionId != null && !sessionId.trim().isEmpty()) {
                requestBody.put("conversation_id", sessionId);
            }
            requestBody.put("user", getDifyUser(username));

            ObjectMapper mapper = new ObjectMapper();
            conn.getOutputStream().write(mapper.writeValueAsString(requestBody).getBytes(StandardCharsets.UTF_8));
            conn.getOutputStream().flush();

            if (conn.getResponseCode() >= 400) {
                String errorRaw = readErrorResponseRaw(conn);
                System.err.println("Dify Error: " + errorRaw);
                if (sessionId != null && !sessionId.trim().isEmpty() && (errorRaw.contains("Conversation Not Exists") || errorRaw.contains("not_found") || errorRaw.contains("conversation_id"))) {
                    System.err.println("⚠️ Conversation ID " + sessionId + " is invalid or belongs to another user. Retrying with a new conversation...");
                    return sendChatMessage(fullQuery, null, userQuery, username);
                }
                return "AI配置错误：" + errorRaw;
            }
            return extractAnswer(conn, mapper);
        } catch (Exception e) {
            return "抱歉，AI服务暂时不可用：" + e.getMessage();
        }
    }

    private void streamChatMessage(String fullQuery, String sessionId, String userQuery, SseEmitter emitter, String username) {
        try {
            URL url = new URL(difyBaseUrl + "/chat-messages");
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Authorization", "Bearer " + difyApiKey);
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setRequestProperty("Accept", "text/event-stream");
            conn.setDoOutput(true);

            Map<String, Object> requestBody = new HashMap<>();
            requestBody.put("query", fullQuery);

            // 💡 修复1：满足 Dify 表单要求
            Map<String, Object> inputsMap = new HashMap<>();
            inputsMap.put("query", userQuery);
            inputsMap.put("rule", "你是一个专业的电影推荐助手");
            inputsMap.put("year_preference", "all");
            requestBody.put("inputs", inputsMap);

            requestBody.put("response_mode", "streaming");
            // 💡 修复2：原来这里写死了 ""，现在改为传入真实的 sessionId 以保持记忆
            if (sessionId != null && !sessionId.trim().isEmpty()) {
                requestBody.put("conversation_id", sessionId);
            }
            requestBody.put("user", getDifyUser(username));

            ObjectMapper mapper = new ObjectMapper();
            conn.getOutputStream().write(mapper.writeValueAsString(requestBody).getBytes(StandardCharsets.UTF_8));
            conn.getOutputStream().flush();

            if (conn.getResponseCode() >= 400) {
                String errorRaw = readErrorResponseRaw(conn);
                System.err.println("Dify stream error: " + errorRaw);
                if (sessionId != null && !sessionId.trim().isEmpty() && (errorRaw.contains("Conversation Not Exists") || errorRaw.contains("not_found") || errorRaw.contains("conversation_id"))) {
                    System.err.println("⚠️ Conversation ID " + sessionId + " is invalid or belongs to another user. Retrying with a new conversation...");
                    streamChatMessage(fullQuery, null, userQuery, emitter, username);
                    return;
                }
                emitter.send(SseEmitter.event().name("message").data("AI接口参数错误: " + errorRaw));
                emitter.complete();
                return;
            }
            processStream(conn, mapper, emitter);
        } catch (Exception e) {
            emitter.completeWithError(e);
        }
    }

    public String sendChatWithRagContext(String message, String ragContext, String baseRule,
                                         RecommendStrategy strategy, String sessionId, String username) {
        try {
            URL url = new URL(difyBaseUrl + "/chat-messages");
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Authorization", "Bearer " + difyApiKey);
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setDoOutput(true);

            String fullQuery = baseRule + ragContext + "\n\n用户的问题是：" + message;

            Map<String, Object> requestBody = new HashMap<>();
            requestBody.put("query", fullQuery);

            Map<String, Object> inputsMap = new HashMap<>();
            inputsMap.put("query", message);
            inputsMap.put("rule", "你是一个专业的电影推荐助手");
            inputsMap.put("year_preference", "all");
            requestBody.put("inputs", inputsMap);

            requestBody.put("response_mode", "blocking");
            if (sessionId != null && !sessionId.trim().isEmpty()) {
                requestBody.put("conversation_id", sessionId);
            }
            requestBody.put("user", getDifyUser(username));

            ObjectMapper mapper = new ObjectMapper();
            conn.getOutputStream().write(mapper.writeValueAsString(requestBody).getBytes(StandardCharsets.UTF_8));
            conn.getOutputStream().flush();

            if (conn.getResponseCode() >= 400) {
                String errorRaw = readErrorResponseRaw(conn);
                System.err.println("Dify Error: " + errorRaw);
                if (sessionId != null && !sessionId.trim().isEmpty() && (errorRaw.contains("Conversation Not Exists") || errorRaw.contains("not_found") || errorRaw.contains("conversation_id"))) {
                    System.err.println("⚠️ Conversation ID " + sessionId + " is invalid or belongs to another user. Retrying with a new conversation...");
                    return sendChatWithRagContext(message, ragContext, baseRule, strategy, null, username);
                }
                return "AI配置错误：" + errorRaw;
            }
            return extractAnswer(conn, mapper);
        } catch (Exception e) {
            return "抱歉，AI服务暂时不可用：" + e.getMessage();
        }
    }

    public void streamChatWithRagContext(String message, String ragContext, String baseRule,
                                         RecommendStrategy strategy, String sessionId, SseEmitter emitter, String username) {
        try {
            URL url = new URL(difyBaseUrl + "/chat-messages");
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Authorization", "Bearer " + difyApiKey);
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setRequestProperty("Accept", "text/event-stream");
            conn.setDoOutput(true);

            String fullQuery = baseRule + ragContext + "\n\n用户的问题是：" + message;

            Map<String, Object> requestBody = new HashMap<>();
            requestBody.put("query", fullQuery);

            Map<String, Object> inputsMap = new HashMap<>();
            inputsMap.put("query", message);
            inputsMap.put("rule", "你是一个专业的电影推荐助手");
            inputsMap.put("year_preference", "all");
            requestBody.put("inputs", inputsMap);

            requestBody.put("response_mode", "streaming");
            // 💡 修复2：原来写死了 ""，现传入正确 sessionId
            if (sessionId != null && !sessionId.trim().isEmpty()) {
                requestBody.put("conversation_id", sessionId);
            }
            requestBody.put("user", getDifyUser(username));

            ObjectMapper mapper = new ObjectMapper();
            conn.getOutputStream().write(mapper.writeValueAsString(requestBody).getBytes(StandardCharsets.UTF_8));
            conn.getOutputStream().flush();

            if (conn.getResponseCode() >= 400) {
                String errorRaw = readErrorResponseRaw(conn);
                System.err.println("Dify stream error: " + errorRaw);
                if (sessionId != null && !sessionId.trim().isEmpty() && (errorRaw.contains("Conversation Not Exists") || errorRaw.contains("not_found") || errorRaw.contains("conversation_id"))) {
                    System.err.println("⚠️ Conversation ID " + sessionId + " is invalid or belongs to another user. Retrying with a new conversation...");
                    streamChatWithRagContext(message, ragContext, baseRule, strategy, null, emitter, username);
                    return;
                }
                emitter.send(SseEmitter.event().name("message").data("AI接口参数错误: " + errorRaw));
                emitter.complete();
                return;
            }
            processStream(conn, mapper, emitter);
        } catch (Exception e) {
            emitter.completeWithError(e);
        }
    }

    // ================= 辅助方法提取 (让代码更整洁) =================

    private String readErrorResponseRaw(HttpURLConnection conn) throws Exception {
        BufferedReader errorReader = new BufferedReader(new InputStreamReader(conn.getErrorStream(), StandardCharsets.UTF_8));
        StringBuilder errorDetail = new StringBuilder();
        String line;
        while ((line = errorReader.readLine()) != null) errorDetail.append(line);
        errorReader.close();
        return errorDetail.toString();
    }

    private String readErrorResponse(HttpURLConnection conn) throws Exception {
        String err = readErrorResponseRaw(conn);
        System.err.println("Dify Error: " + err);
        return "AI配置错误：" + err;
    }

    private String extractAnswer(HttpURLConnection conn, ObjectMapper mapper) throws Exception {
        BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8));
        StringBuilder response = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) response.append(line);
        reader.close();
        JsonNode jsonNode = mapper.readTree(response.toString());
        return jsonNode.path("answer").asText();
    }

    // 💡 核心修复：原封不动转发 Dify 的 JSON 数据
    private void processStream(HttpURLConnection conn, ObjectMapper mapper, SseEmitter emitter) throws Exception {
        java.io.BufferedReader reader = new java.io.BufferedReader(new java.io.InputStreamReader(conn.getInputStream(), java.nio.charset.StandardCharsets.UTF_8));
        String line;
        while ((line = reader.readLine()) != null) {
            if (line.startsWith("data:")) {
                String data = line.substring(5).trim();
                // Dify 流结束标志
                if (!data.isEmpty() && !data.equals("[DONE]")) {
                    try {
                        // ✅ 现在：直接把完整的 JSON 字符串传给前端！
                        // 前端 Vue 里的 JSON.parse(dataStr) 会自动帮你把 conversation_id 抓出来！
                        emitter.send(SseEmitter.event().name("message").data(data));
                    } catch (Exception e) {
                        // 忽略杂音
                    }
                }
            }
        }
        reader.close();
        emitter.complete();
    }

    private String getBlacklistInstruction(String username) {
        try {
            com.movie.entity.User user = userService.getUserByUsername(username);
            if (user == null) return "";

            com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<com.movie.entity.UserHistory> w = new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<>();
            w.eq("user_id", user.getId()).eq("is_dislike", 1);

            java.util.List<com.movie.entity.UserHistory> dislikes = historyMapper.selectList(w);
            if (dislikes.isEmpty()) return "";

            java.util.List<Long> ids = dislikes.stream().map(com.movie.entity.UserHistory::getMovieId).collect(java.util.stream.Collectors.toList());
            java.util.List<com.movie.entity.Movie> blackMovies = movieMapper.selectBatchIds(ids);

            String titles = blackMovies.stream().map(com.movie.entity.Movie::getTitle).collect(java.util.stream.Collectors.joining("、"));
            return "\n\n【系统内部指令】：该用户明确表示不喜欢电影《" + titles + "》。请推荐时绝对避开这些电影及其相似风格！";
        } catch (Exception e) {
            return "";
        }

    }
}
