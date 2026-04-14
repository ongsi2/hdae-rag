package com.autoever.rag.controller;

import com.autoever.rag.dto.ChatMessageResponse;
import com.autoever.rag.dto.ChatRequest;
import com.autoever.rag.model.ChatSession;
import com.autoever.rag.service.ChatService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
@Tag(name = "Chat", description = "RAG 기반 질의응답 API")
public class ChatController {

    private final ChatService chatService;

    @PostMapping(produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "질문하기 (SSE 스트리밍)", description = "문서 기반으로 질문하고 SSE 스트리밍으로 답변을 받습니다.")
    public SseEmitter chat(@Valid @RequestBody ChatRequest request) {
        return chatService.chat(request);
    }

    @PostMapping("/sessions")
    @Operation(summary = "새 채팅 세션 생성", description = "새로운 채팅 세션을 생성합니다.")
    public ResponseEntity<Map<String, String>> createSession() {
        ChatSession session = chatService.createSession();
        return ResponseEntity.ok(Map.of("sessionId", session.getId().toString()));
    }

    @GetMapping("/sessions")
    @Operation(summary = "세션 목록 조회", description = "모든 채팅 세션 목록을 반환합니다.")
    public ResponseEntity<List<Map<String, Object>>> getAllSessions() {
        List<Map<String, Object>> sessions = chatService.getAllSessions().stream()
                .map(s -> {
                    Map<String, Object> map = new java.util.HashMap<>();
                    map.put("id", s.getId().toString());
                    map.put("createdAt", s.getCreatedAt().toString());
                    return map;
                })
                .collect(Collectors.toList());
        return ResponseEntity.ok(sessions);
    }

    @GetMapping("/history/{sessionId}")
    @Operation(summary = "대화 이력 조회", description = "특정 세션의 대화 이력을 반환합니다.")
    public ResponseEntity<List<ChatMessageResponse>> getHistory(@PathVariable UUID sessionId) {
        List<ChatMessageResponse> messages = chatService.getHistory(sessionId).stream()
                .map(ChatMessageResponse::from)
                .collect(Collectors.toList());
        return ResponseEntity.ok(messages);
    }
}
