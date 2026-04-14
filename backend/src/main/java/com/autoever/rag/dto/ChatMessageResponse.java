package com.autoever.rag.dto;

import com.autoever.rag.model.ChatMessage;
import lombok.*;

import java.time.LocalDateTime;

@Getter @Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChatMessageResponse {
    private Long id;
    private String role;
    private String content;
    private Integer tokensUsed;
    private Long responseTimeMs;
    private LocalDateTime createdAt;

    public static ChatMessageResponse from(ChatMessage msg) {
        return ChatMessageResponse.builder()
                .id(msg.getId())
                .role(msg.getRole())
                .content(msg.getContent())
                .tokensUsed(msg.getTokensUsed())
                .responseTimeMs(msg.getResponseTimeMs())
                .createdAt(msg.getCreatedAt())
                .build();
    }
}
