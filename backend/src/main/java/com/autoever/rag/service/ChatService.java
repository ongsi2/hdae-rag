package com.autoever.rag.service;

import com.autoever.rag.dto.ChatRequest;
import com.autoever.rag.model.ChatMessage;
import com.autoever.rag.model.ChatSession;
import com.autoever.rag.model.DocumentChunk;
import com.autoever.rag.repository.ChatMessageRepository;
import com.autoever.rag.repository.ChatSessionRepository;
import com.autoever.rag.repository.DocumentChunkRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ChatService {

    private final WebClient openAiWebClient;
    private final EmbeddingService embeddingService;
    private final DocumentChunkRepository chunkRepository;
    private final ChatSessionRepository sessionRepository;
    private final ChatMessageRepository messageRepository;
    private final RedisTemplate<String, Object> redisTemplate;
    private final ObjectMapper objectMapper;

    @Value("${openai.chat-model}")
    private String chatModel;

    @Value("${rag.top-k}")
    private int topK;

    @Value("${rag.cache-ttl-seconds}")
    private int cacheTtlSeconds;

    private static final String CHAT_CACHE_PREFIX = "chat:";

    public ChatSession createSession() {
        ChatSession session = ChatSession.builder().build();
        return sessionRepository.save(session);
    }

    public SseEmitter chat(ChatRequest request) {
        SseEmitter emitter = new SseEmitter(300_000L); // 5 min timeout
        long startTime = System.currentTimeMillis();

        // Get or create session
        UUID sessionId = request.getSessionId();
        ChatSession session;
        if (sessionId != null) {
            session = sessionRepository.findById(sessionId)
                    .orElseGet(this::createSession);
        } else {
            session = createSession();
        }

        // Save user message
        ChatMessage userMessage = ChatMessage.builder()
                .session(session)
                .role("user")
                .content(request.getQuestion())
                .build();
        messageRepository.save(userMessage);

        // Check cache
        String cacheKey = CHAT_CACHE_PREFIX + hashQuestion(request.getQuestion());
        Object cached = redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) {
            handleCachedResponse(emitter, session, cached.toString(), startTime);
            return emitter;
        }

        // RAG: embed question → search similar chunks → generate answer
        processRagQuery(emitter, session, request.getQuestion(), startTime, cacheKey);

        return emitter;
    }

    private void processRagQuery(SseEmitter emitter, ChatSession session,
                                  String question, long startTime, String cacheKey) {
        new Thread(() -> {
            try {
                // 1. Embed the question
                List<Float> questionEmbedding = embeddingService.generateEmbeddingSync(question);
                String embeddingStr = embeddingService.embeddingToString(questionEmbedding);

                // 2. Search similar chunks
                List<DocumentChunk> relevantChunks = chunkRepository.findSimilarChunks(embeddingStr, topK);

                // 3. Build context
                String context = relevantChunks.stream()
                        .map(chunk -> String.format("[문서: %s, 청크 #%d]\n%s",
                                chunk.getDocument().getFilename(),
                                chunk.getChunkIndex(),
                                chunk.getContent()))
                        .collect(Collectors.joining("\n\n---\n\n"));

                // 4. Build messages for ChatGPT
                List<Map<String, String>> messages = buildMessages(session, question, context);

                // 5. Send source chunks info
                List<Map<String, Object>> sources = relevantChunks.stream()
                        .map(chunk -> {
                            Map<String, Object> source = new HashMap<>();
                            source.put("documentId", chunk.getDocument().getId());
                            source.put("filename", chunk.getDocument().getFilename());
                            source.put("chunkIndex", chunk.getChunkIndex());
                            source.put("content", chunk.getContent());
                            return source;
                        })
                        .collect(Collectors.toList());

                emitter.send(SseEmitter.event()
                        .name("sources")
                        .data(objectMapper.writeValueAsString(Map.of(
                                "sessionId", session.getId().toString(),
                                "sources", sources))));

                // 6. Stream response from OpenAI
                streamChatResponse(emitter, session, messages, startTime, cacheKey);

            } catch (Exception e) {
                log.error("Error processing RAG query", e);
                try {
                    emitter.send(SseEmitter.event().name("error").data("처리 중 오류가 발생했습니다."));
                    emitter.complete();
                } catch (IOException ignored) {}
            }
        }).start();
    }

    private void streamChatResponse(SseEmitter emitter, ChatSession session,
                                     List<Map<String, String>> messages,
                                     long startTime, String cacheKey) {
        try {
            Map<String, Object> request = new HashMap<>();
            request.put("model", chatModel);
            request.put("messages", messages);
            request.put("stream", true);
            request.put("temperature", 0.7);
            request.put("max_tokens", 2000);

            StringBuilder fullResponse = new StringBuilder();

            openAiWebClient.post()
                    .uri("/v1/chat/completions")
                    .bodyValue(request)
                    .retrieve()
                    .bodyToFlux(String.class)
                    .doOnNext(chunk -> {
                        try {
                            if (chunk.equals("[DONE]")) return;
                            JsonNode root = objectMapper.readTree(chunk);
                            JsonNode delta = root.path("choices").get(0).path("delta");
                            if (delta.has("content")) {
                                String content = delta.get("content").asText();
                                fullResponse.append(content);
                                emitter.send(SseEmitter.event()
                                        .name("message")
                                        .data(content));
                            }
                        } catch (Exception e) {
                            log.debug("Error parsing stream chunk: {}", chunk);
                        }
                    })
                    .doOnComplete(() -> {
                        try {
                            long responseTime = System.currentTimeMillis() - startTime;

                            // Save assistant message
                            ChatMessage assistantMessage = ChatMessage.builder()
                                    .session(session)
                                    .role("assistant")
                                    .content(fullResponse.toString())
                                    .responseTimeMs(responseTime)
                                    .build();
                            messageRepository.save(assistantMessage);

                            // Cache the response
                            redisTemplate.opsForValue().set(cacheKey, fullResponse.toString(),
                                    Duration.ofSeconds(cacheTtlSeconds));

                            emitter.send(SseEmitter.event().name("done").data(""));
                            emitter.complete();
                        } catch (IOException e) {
                            log.error("Error completing SSE", e);
                        }
                    })
                    .doOnError(error -> {
                        log.error("Stream error", error);
                        try {
                            emitter.send(SseEmitter.event().name("error").data("스트리밍 중 오류가 발생했습니다."));
                            emitter.complete();
                        } catch (IOException ignored) {}
                    })
                    .subscribe();

        } catch (Exception e) {
            log.error("Error starting chat stream", e);
            try {
                emitter.send(SseEmitter.event().name("error").data("오류가 발생했습니다."));
                emitter.complete();
            } catch (IOException ignored) {}
        }
    }

    private List<Map<String, String>> buildMessages(ChatSession session, String question, String context) {
        List<Map<String, String>> messages = new ArrayList<>();

        // System prompt
        messages.add(Map.of("role", "system", "content",
                """
                당신은 문서 기반 질의응답 AI 어시스턴트입니다.
                아래 제공된 문서 컨텍스트를 기반으로 사용자의 질문에 정확하게 답변하세요.

                규칙:
                1. 제공된 컨텍스트에 있는 정보만을 기반으로 답변하세요.
                2. 컨텍스트에서 답을 찾을 수 없는 경우, "제공된 문서에서 해당 정보를 찾을 수 없습니다."라고 답변하세요.
                3. 답변은 한국어로 작성하세요.
                4. 마크다운 형식을 사용하여 가독성 있게 답변하세요.
                5. 가능한 경우 출처(문서명, 청크 번호)를 언급하세요.
                """));

        // Previous conversation context (last 10 messages)
        List<ChatMessage> history = messageRepository.findBySessionIdOrderByCreatedAtAsc(session.getId());
        int startIdx = Math.max(0, history.size() - 10);
        for (int i = startIdx; i < history.size(); i++) {
            ChatMessage msg = history.get(i);
            messages.add(Map.of("role", msg.getRole(), "content", msg.getContent()));
        }

        // Current question with context
        String userPrompt = String.format("""
                ## 참고 문서 컨텍스트:
                %s

                ## 질문:
                %s
                """, context, question);
        messages.add(Map.of("role", "user", "content", userPrompt));

        return messages;
    }

    private void handleCachedResponse(SseEmitter emitter, ChatSession session, String cachedAnswer, long startTime) {
        new Thread(() -> {
            try {
                emitter.send(SseEmitter.event().name("message").data(cachedAnswer));

                long responseTime = System.currentTimeMillis() - startTime;
                ChatMessage assistantMessage = ChatMessage.builder()
                        .session(session)
                        .role("assistant")
                        .content(cachedAnswer)
                        .responseTimeMs(responseTime)
                        .build();
                messageRepository.save(assistantMessage);

                emitter.send(SseEmitter.event().name("done").data(""));
                emitter.complete();
            } catch (IOException e) {
                log.error("Error sending cached response", e);
            }
        }).start();
    }

    public List<ChatMessage> getHistory(UUID sessionId) {
        return messageRepository.findBySessionIdOrderByCreatedAtAsc(sessionId);
    }

    public List<ChatSession> getAllSessions() {
        return sessionRepository.findAllByOrderByCreatedAtDesc();
    }

    private String hashQuestion(String question) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(question.toLowerCase().trim().getBytes());
            return Base64.getUrlEncoder().withoutPadding().encodeToString(hash).substring(0, 16);
        } catch (Exception e) {
            return String.valueOf(question.hashCode());
        }
    }
}
