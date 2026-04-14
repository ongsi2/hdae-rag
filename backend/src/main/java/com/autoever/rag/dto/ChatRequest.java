package com.autoever.rag.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

import java.util.UUID;

@Getter @Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChatRequest {

    private UUID sessionId;

    @NotBlank(message = "질문을 입력해주세요.")
    private String question;
}
