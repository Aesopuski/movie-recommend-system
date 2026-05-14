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
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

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

    private final ExecutorService executor = Executors.newCachedThreadPool();

    public SseEmitter chat(String message, String sessionId) {
        SseEmitter emitter = new SseEmitter(300000L);
        executor.execute(() -> {
            try {
                RecommendStrategy strategy = getActiveStrategy();
                String fullQuery = buildInputs(message, strategy, "");
                String response = sendChatMessage(fullQuery, sessionId, message);
                emitter.send(SseEmitter.event().name("message").data(response));
                emitter.complete();
            } catch (Exception e) {
                emitter.completeWithError(e);
            }
        });
        return emitter;
    }

    public SseEmitter chatStream(String message, String sessionId) {
        SseEmitter emitter = new SseEmitter(300000L);
        executor.execute(() -> {
            try {
                if (difyApiKey == null || difyApiKey.isBlank()) {
                    emitter.send(SseEmitter.event().data("未配置 DIFY_API_KEY 环境变量，无法连接 Dify。"));
                    emitter.complete();
                    return;
                }
                RecommendStrategy strategy = getActiveStrategy();
                List<Movie> candidateMovies = movieService.getRecommendedMovies(10);
                StringBuilder contextBuilder = new StringBuilder();
                contextBuilder.append("\n\n【系统内部召回的候选电影池】：\n");
                for (Movie m : candidateMovies) {
                    contextBuilder.append(String.format("- 《%s》(评分:%.1f, 年份:%d)\n",
                            m.getTitle(), m.getScore(), m.getYear()));
                }
                String fullQuery = buildInputs(message, strategy, contextBuilder.toString());
                streamChatMessage(fullQuery, sessionId, message, emitter);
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
        String baseRule = "你是一个专业的电影推荐助手。请务必结合用户的提问，优先从下面【系统内部召回的候选电影池】中挑选2-3部最合适的电影进行推荐，并给出极具感染力的推荐理由。如果候选池里都不符合，你再自己补充。";
        return baseRule + candidateContext + "\n\n用户的问题是：" + message;
    }

    // ================= 核心修复区域：补齐 inputs 参数，修复记忆 BUG =================

    private String sendChatMessage(String fullQuery, String sessionId, String userQuery) {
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
            requestBody.put("conversation_id", (sessionId != null) ? sessionId : "");
            requestBody.put("user", (sessionId != null && !sessionId.isEmpty()) ? sessionId : "default-user");

            ObjectMapper mapper = new ObjectMapper();
            conn.getOutputStream().write(mapper.writeValueAsString(requestBody).getBytes(StandardCharsets.UTF_8));
            conn.getOutputStream().flush();

            if (conn.getResponseCode() >= 400) return readErrorResponse(conn);
            return extractAnswer(conn, mapper);
        } catch (Exception e) {
            return "抱歉，AI服务暂时不可用：" + e.getMessage();
        }
    }

    private void streamChatMessage(String fullQuery, String sessionId, String userQuery, SseEmitter emitter) {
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
            requestBody.put("conversation_id", (sessionId != null) ? sessionId : "");
            requestBody.put("user", (sessionId != null && !sessionId.isEmpty()) ? sessionId : "default-user");

            ObjectMapper mapper = new ObjectMapper();
            conn.getOutputStream().write(mapper.writeValueAsString(requestBody).getBytes(StandardCharsets.UTF_8));
            conn.getOutputStream().flush();

            if (conn.getResponseCode() >= 400) {
                System.err.println("Dify stream error: " + readErrorResponseRaw(conn));
                emitter.send(SseEmitter.event().name("message").data("AI接口参数错误，请看后端日志"));
                emitter.complete();
                return;
            }
            processStream(conn, mapper, emitter);
        } catch (Exception e) {
            emitter.completeWithError(e);
        }
    }

    public String sendChatWithRagContext(String message, String ragContext, String baseRule,
                                         RecommendStrategy strategy, String sessionId) {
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
            requestBody.put("conversation_id", (sessionId != null) ? sessionId : "");
            requestBody.put("user", (sessionId != null && !sessionId.isEmpty()) ? sessionId : "default-user");

            ObjectMapper mapper = new ObjectMapper();
            conn.getOutputStream().write(mapper.writeValueAsString(requestBody).getBytes(StandardCharsets.UTF_8));
            conn.getOutputStream().flush();

            if (conn.getResponseCode() >= 400) return readErrorResponse(conn);
            return extractAnswer(conn, mapper);
        } catch (Exception e) {
            return "抱歉，AI服务暂时不可用：" + e.getMessage();
        }
    }

    public void streamChatWithRagContext(String message, String ragContext, String baseRule,
                                         RecommendStrategy strategy, String sessionId, SseEmitter emitter) {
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
            requestBody.put("conversation_id", (sessionId != null) ? sessionId : "");
            requestBody.put("user", (sessionId != null && !sessionId.isEmpty()) ? sessionId : "default-user");

            ObjectMapper mapper = new ObjectMapper();
            conn.getOutputStream().write(mapper.writeValueAsString(requestBody).getBytes(StandardCharsets.UTF_8));
            conn.getOutputStream().flush();

            if (conn.getResponseCode() >= 400) {
                System.err.println("Dify stream error: " + readErrorResponseRaw(conn));
                emitter.send(SseEmitter.event().name("message").data("AI接口参数错误，请看后端日志"));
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

    private void processStream(HttpURLConnection conn, ObjectMapper mapper, SseEmitter emitter) throws Exception {
        BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8));
        String line;
        while ((line = reader.readLine()) != null) {
            if (line.startsWith("data:")) {
                String data = line.substring(5).trim();
                if (!data.isEmpty() && !data.equals("[DONE]")) {
                    try {
                        JsonNode node = mapper.readTree(data);
                        String answer = node.has("answer") ? node.path("answer").asText() : node.path("content").asText();
                        if (!answer.isEmpty()) {
                            emitter.send(SseEmitter.event().name("message").data(answer));
                        }
                    } catch (Exception e) {
                        // 忽略流中的杂音
                    }
                }
            }
        }
        reader.close();
        emitter.complete();
    }

    // 省略了 syncMovieToDify 方法以节省长度，如果你用到它，请把它贴回最下面
}