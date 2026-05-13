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
import java.util.ArrayList;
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

                emitter.send(SseEmitter.event()
                        .name("message")
                        .data(response));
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
                    emitter.send(SseEmitter.event()
                            .data("未配置 DIFY_API_KEY 环境变量，无法连接 Dify。"));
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
            requestBody.put("inputs", Map.of("query", userQuery));
            requestBody.put("response_mode", "blocking");
            requestBody.put("conversation_id", sessionId);
            requestBody.put("user", sessionId != null ? sessionId : "default-user");

            ObjectMapper mapper = new ObjectMapper();
            String json = mapper.writeValueAsString(requestBody);

            conn.getOutputStream().write(json.getBytes(StandardCharsets.UTF_8));
            conn.getOutputStream().flush();

            int responseCode = conn.getResponseCode();
            if (responseCode >= 400) {
                BufferedReader errorReader = new BufferedReader(
                        new InputStreamReader(conn.getErrorStream(), StandardCharsets.UTF_8));
                StringBuilder errorDetail = new StringBuilder();
                String line;
                while ((line = errorReader.readLine()) != null) {
                    errorDetail.append(line);
                }
                errorReader.close();
                System.err.println("Dify 返回的 400 错误详情: " + errorDetail.toString());
                return "AI配置错误：" + errorDetail.toString();
            }
            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8));
            StringBuilder response = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                response.append(line);
            }
            reader.close();

            JsonNode jsonNode = mapper.readTree(response.toString());
            return jsonNode.path("answer").asText();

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
            requestBody.put("inputs", Map.of("query", userQuery)); // 把用户的 query 放到 inputs 里
            requestBody.put("response_mode", "streaming");
            requestBody.put("conversation_id", "");
            requestBody.put("user", (sessionId != null && !sessionId.isEmpty()) ? sessionId : "default-user");

            ObjectMapper mapper = new ObjectMapper();
            String json = mapper.writeValueAsString(requestBody);

            conn.getOutputStream().write(json.getBytes(StandardCharsets.UTF_8));
            conn.getOutputStream().flush();

            int responseCode = conn.getResponseCode();
            if (responseCode >= 400) {
                BufferedReader errorReader = new BufferedReader(
                        new InputStreamReader(conn.getErrorStream(), StandardCharsets.UTF_8));
                StringBuilder errorMsg = new StringBuilder();
                String errorLine;
                while ((errorLine = errorReader.readLine()) != null) {
                    errorMsg.append(errorLine);
                }
                errorReader.close();

                System.err.println("❌❌❌ Dify 拒绝了请求 (400)！真实原因如下：");
                System.err.println(errorMsg.toString());
                System.err.println("请求发送的 JSON 内容是: " + json);
                System.err.println("❌❌❌");

                emitter.send(SseEmitter.event().name("message").data("AI 接口参数错误，请看后端控制台红字日志！"));
                emitter.complete();
                return;
            }

            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8));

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
                            // Parse error ignored
                        }
                    }
                }
            }
            reader.close();
            emitter.complete();

        } catch (Exception e) {
            System.err.println("💥 发送请求时发生严重异常：" + e.getMessage());
            emitter.completeWithError(e);
        }
    }

    public boolean syncMovieToDify(Long movieId, String movieTitle, String movieDescription) {
        try {
            RestTemplate restTemplate = new RestTemplate();
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("Authorization", "Bearer " + difyApiKey);

            Map<String, Object> document = new HashMap<>();
            document.put("title", movieTitle);
            document.put("content", movieDescription);
            document.put("metadata", Map.of("movie_id", movieId));

            HttpEntity<Map<String, Object>> request = new HttpEntity<>(document, headers);
            ResponseEntity<String> response = restTemplate.postForEntity(
                    difyBaseUrl + "/datasets/documents", request, String.class);

            return response.getStatusCode().is2xxSuccessful();
        } catch (Exception e) {
            return false;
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
            requestBody.put("inputs", Map.of("query", message)); // 放用户 query 到 inputs
            requestBody.put("response_mode", "blocking");
            requestBody.put("conversation_id", sessionId != null ? sessionId : "");
            requestBody.put("user", sessionId != null ? sessionId : "default-user");

            ObjectMapper mapper = new ObjectMapper();
            String json = mapper.writeValueAsString(requestBody);

            conn.getOutputStream().write(json.getBytes(StandardCharsets.UTF_8));
            conn.getOutputStream().flush();

            int responseCode = conn.getResponseCode();
            if (responseCode >= 400) {
                BufferedReader errorReader = new BufferedReader(
                        new InputStreamReader(conn.getErrorStream(), StandardCharsets.UTF_8));
                StringBuilder errorDetail = new StringBuilder();
                String line;
                while ((line = errorReader.readLine()) != null) {
                    errorDetail.append(line);
                }
                errorReader.close();
                System.err.println("Dify RAG error: " + errorDetail.toString());
                return "AI配置错误：" + errorDetail.toString();
            }

            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8));
            StringBuilder response = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                response.append(line);
            }
            reader.close();

            JsonNode jsonNode = mapper.readTree(response.toString());
            return jsonNode.path("answer").asText();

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
            requestBody.put("inputs", Map.of("query", message)); // 放用户 query 到 inputs
            requestBody.put("response_mode", "streaming");
            requestBody.put("conversation_id", "");
            requestBody.put("user", sessionId != null ? sessionId : "default-user");

            ObjectMapper mapper = new ObjectMapper();
            String json = mapper.writeValueAsString(requestBody);

            conn.getOutputStream().write(json.getBytes(StandardCharsets.UTF_8));
            conn.getOutputStream().flush();

            int responseCode = conn.getResponseCode();
            if (responseCode >= 400) {
                BufferedReader errorReader = new BufferedReader(
                        new InputStreamReader(conn.getErrorStream(), StandardCharsets.UTF_8));
                StringBuilder errorMsg = new StringBuilder();
                String errorLine;
                while ((errorLine = errorReader.readLine()) != null) {
                    errorMsg.append(errorLine);
                }
                errorReader.close();
                System.err.println("Dify RAG stream error: " + errorMsg.toString());
                emitter.send(SseEmitter.event().name("message").data("AI接口参数错误"));
                emitter.complete();
                return;
            }

            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8));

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
                            // Parse error ignored
                        }
                    }
                }
            }
            reader.close();
            emitter.complete();

        } catch (Exception e) {
            emitter.completeWithError(e);
        }
    }
}
