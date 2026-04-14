package com.autoever.rag.dto;

import lombok.*;

@Getter @Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StatsResponse {
    private long totalDocuments;
    private long completedDocuments;
    private long processingDocuments;
    private long totalChunks;
    private long totalQuestions;
    private long totalTokensUsed;
    private double averageResponseTimeMs;
}
