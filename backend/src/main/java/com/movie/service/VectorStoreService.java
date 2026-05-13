package com.movie.service;

import com.movie.entity.Movie;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Service
public class VectorStoreService {

    @Autowired
    private EmbeddingService embeddingService;

    @Autowired
    private MovieService movieService;

    private final Map<Long, float[]> movieVectors = new ConcurrentHashMap<>();
    private final Map<Long, Movie> movieCache = new ConcurrentHashMap<>();

    @PostConstruct
    public void init() {
        if (!embeddingService.isConfigured()) {
            System.out.println("向量库跳过初始化：未配置 Embedding API Key");
            return;
        }
        try {
            System.out.println("Starting vector store initialization...");
            syncAllMoviesToVectorStore();
            System.out.println("Vector store initialization completed. Total movies: " + movieVectors.size());
        } catch (Exception e) {
            System.err.println("Vector store initialization failed: " + e.getClass().getName() + " - " + e.getMessage());
            e.printStackTrace();
        }
    }

    public boolean isVectorSearchAvailable() {
        return embeddingService.isConfigured() && !movieVectors.isEmpty();
    }

    public void syncAllMoviesToVectorStore() {
        List<Movie> movies = movieService.getAllMovies();
        int count = 0;
        for (Movie movie : movies) {
            try {
                upsertMovieToVectorStore(movie);
                count++;
            } catch (Exception e) {
                System.err.println("Failed to sync movie " + movie.getId() + ": " + e.getMessage());
            }
        }
        System.out.println("Vector store initialized with " + count + " movies");
    }

    public void upsertMovieToVectorStore(Movie movie) {
        if (!embeddingService.isConfigured()) {
            return;
        }
        String content = buildMovieContent(movie);
        float[] embedding = embeddingService.generateEmbedding(content);
        movieVectors.put(movie.getId(), embedding);
        movieCache.put(movie.getId(), movie);
    }

    private String buildMovieContent(Movie movie) {
        StringBuilder sb = new StringBuilder();
        sb.append("电影名称：").append(movie.getTitle()).append("\n");
        sb.append("上映年份：").append(movie.getYear()).append("\n");
        sb.append("评分：").append(movie.getScore()).append("\n");
        sb.append("类型：").append(movie.getGenre()).append("\n");
        sb.append("导演：").append(movie.getDirector()).append("\n");
        sb.append("主演：").append(movie.getActors()).append("\n");
        if (movie.getDescription() != null) {
            sb.append("简介：").append(movie.getDescription()).append("\n");
        }
        return sb.toString();
    }

    public List<Movie> searchSimilarMovies(String query, int topK) {
        if (!isVectorSearchAvailable()) {
            return movieService.searchMovies(query, topK);
        }
        try {
            float[] queryEmbedding = embeddingService.generateEmbedding(query);

            List<Map.Entry<Long, Double>> similarities = new ArrayList<>();

            for (Map.Entry<Long, float[]> entry : movieVectors.entrySet()) {
                double similarity = cosineSimilarity(queryEmbedding, entry.getValue());
                similarities.add(new AbstractMap.SimpleEntry<>(entry.getKey(), similarity));
            }

            return similarities.stream()
                    .sorted((a, b) -> Double.compare(b.getValue(), a.getValue()))
                    .limit(topK)
                    .map(entry -> movieCache.get(entry.getKey()))
                    .filter(Objects::nonNull)
                    .collect(Collectors.toList());
        } catch (Exception e) {
            System.err.println("Vector search failed: " + e.getMessage());
            return List.of();
        }
    }

    private double cosineSimilarity(float[] vecA, float[] vecB) {
        if (vecA.length != vecB.length) {
            return 0.0;
        }

        double dotProduct = 0.0;
        double normA = 0.0;
        double normB = 0.0;

        for (int i = 0; i < vecA.length; i++) {
            dotProduct += vecA[i] * vecB[i];
            normA += vecA[i] * vecA[i];
            normB += vecB[i] * vecB[i];
        }

        if (normA == 0 || normB == 0) {
            return 0.0;
        }

        return dotProduct / (Math.sqrt(normA) * Math.sqrt(normB));
    }

    public void deleteMovieFromVectorStore(Long movieId) {
        movieVectors.remove(movieId);
        movieCache.remove(movieId);
    }

    public int getVectorStoreSize() {
        return movieVectors.size();
    }
}
