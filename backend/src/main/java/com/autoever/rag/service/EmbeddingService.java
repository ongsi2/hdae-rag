package com.autoever.rag.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.CompletableFuture;

@Service
@RequiredArgsConstructor
@Slf4j
public class EmbeddingService {

    private final WebClient openAiWebClient;
    private final RedisTemplate<String, Object> redisTemplate;
    private final ObjectMapper objectMapper;

    @Value("${openai.embedding-model}")
    private String embeddingModel;

    private static final String EMBEDDING_CACHE_PREFIX = "emb:";

    @Async("embeddingExecutor")
    public CompletableFuture<List<Float>> generateEmbedding(String text) {
        String cacheKey = EMBEDDING_CACHE_PREFIX + hashText(text);

        // Check Redis cache
        Object cached = redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) {
            log.debug("Embedding cache hit for text hash: {}", cacheKey);
            @SuppressWarnings("unchecked")
            List<Float> cachedEmbedding = (List<Float>) cached;
            return CompletableFuture.completedFuture(cachedEmbedding);
        }

        // Call OpenAI API
        Map<String, Object> request = Map.of(
                "input", text,
                "model", embeddingModel
        );

        String response = openAiWebClient.post()
                .uri("/v1/embeddings")
                .bodyValue(request)
                .retrieve()
                .bodyToMono(String.class)
                .block();

        try {
            JsonNode root = objectMapper.readTree(response);
            JsonNode embeddingNode = root.path("data").get(0).path("embedding");
            List<Float> embedding = new ArrayList<>();
            for (JsonNode val : embeddingNode) {
                embedding.add(val.floatValue());
            }

            // Cache the embedding
            redisTemplate.opsForValue().set(cacheKey, embedding, Duration.ofHours(24));
            log.debug("Embedding generated and cached for text hash: {}", cacheKey);

            return CompletableFuture.completedFuture(embedding);
        } catch (Exception e) {
            log.error("Failed to parse embedding response", e);
            return CompletableFuture.failedFuture(e);
        }
    }

    public List<Float> generateEmbeddingSync(String text) {
        try {
            return generateEmbedding(text).get();
        } catch (Exception e) {
            throw new RuntimeException("Failed to generate embedding", e);
        }
    }

    public String embeddingToString(List<Float> embedding) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < embedding.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(embedding.get(i));
        }
        sb.append("]");
        return sb.toString();
    }

    private String hashText(String text) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(text.getBytes());
            return Base64.getUrlEncoder().withoutPadding().encodeToString(hash).substring(0, 16);
        } catch (NoSuchAlgorithmException e) {
            return String.valueOf(text.hashCode());
        }
    }
}
