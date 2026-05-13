package com.movie.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import okhttp3.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Service
public class EmbeddingService {

    private final OkHttpClient client;
    private final ObjectMapper mapper;
    private final String apiKey;
    private final String baseUrl;
    private final String embeddingModel;
    private final boolean configured;

    public EmbeddingService(@Value("${embedding.openai.api-key:}") String apiKey,
                            @Value("${embedding.openai.base-url:https://api.openai.com/v1/}") String baseUrl,
                            @Value("${embedding.openai.model:text-embedding-3-small}") String embeddingModel) {
        System.out.println("EmbeddingService initializing with baseUrl: " + baseUrl);

        this.configured = apiKey != null && !apiKey.isBlank();
        this.apiKey = apiKey;
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl : baseUrl + "/";
        this.embeddingModel = embeddingModel;
        
        this.client = new OkHttpClient.Builder()
                .connectTimeout(60, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .writeTimeout(60, TimeUnit.SECONDS)
                .build();
        
        this.mapper = new ObjectMapper();
        
        if (!this.configured) {
            System.out.println("Embedding API key 未配置，向量检索将自动降级为关键词召回");
        } else {
            System.out.println("EmbeddingService initialized successfully");
        }
    }

    public boolean isConfigured() {
        return configured;
    }

    public float[] generateEmbedding(String text) {
        if (!configured) {
            throw new IllegalStateException("Embedding API not configured");
        }
        try {
            List<float[]> embeddings = generateEmbeddings(Collections.singletonList(text));
            return embeddings.get(0);
        } catch (Exception e) {
            System.err.println("Error generating embedding: " + e.getMessage());
            e.printStackTrace();
            throw new RuntimeException("Embedding generation failed", e);
        }
    }

    public List<float[]> generateEmbeddings(List<String> texts) {
        if (!configured) {
            throw new IllegalStateException("Embedding API not configured");
        }
        try {
            System.out.println("Calling embedding API for " + texts.size() + " text(s)");
            
            ObjectNode requestBody = mapper.createObjectNode();
            requestBody.put("model", embeddingModel);
            ArrayNode inputArray = requestBody.putArray("input");
            for (String text : texts) {
                inputArray.add(text);
            }

            String jsonBody = mapper.writeValueAsString(requestBody);
            
            Request request = new Request.Builder()
                    .url(baseUrl + "embeddings")
                    .addHeader("Authorization", "Bearer " + apiKey)
                    .addHeader("Content-Type", "application/json")
                    .post(RequestBody.create(jsonBody, MediaType.parse("application/json")))
                    .build();

            try (Response response = client.newCall(request).execute()) {
                if (!response.isSuccessful()) {
                    String errorBody = response.body() != null ? response.body().string() : "No response body";
                    System.err.println("Embedding API error (code " + response.code() + "): " + errorBody);
                    throw new RuntimeException("Embedding API call failed: HTTP " + response.code() + " - " + errorBody);
                }

                String responseBody = response.body().string();
                System.out.println("Embedding API response received");

                JsonNode root = mapper.readTree(responseBody);
                JsonNode dataArray = root.get("data");

                List<float[]> embeddings = new ArrayList<>();
                for (JsonNode dataItem : dataArray) {
                    ArrayNode embeddingArray = (ArrayNode) dataItem.get("embedding");
                    float[] embedding = new float[embeddingArray.size()];
                    for (int i = 0; i < embeddingArray.size(); i++) {
                        embedding[i] = embeddingArray.get(i).floatValue();
                    }
                    embeddings.add(embedding);
                }

                System.out.println("Successfully generated " + embeddings.size() + " embedding(s)");
                return embeddings;
            }
        } catch (IOException e) {
            System.err.println("IO error in embedding generation: " + e.getMessage());
            e.printStackTrace();
            throw new RuntimeException("IO error in embedding generation", e);
        }
    }

    public int getEmbeddingDimension() {
        return 1536;
    }
}
