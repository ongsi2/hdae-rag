package com.autoever.rag.service;

import com.autoever.rag.dto.StatsResponse;
import com.autoever.rag.repository.ChatMessageRepository;
import com.autoever.rag.repository.DocumentChunkRepository;
import com.autoever.rag.repository.DocumentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class StatsService {

    private final DocumentRepository documentRepository;
    private final DocumentChunkRepository chunkRepository;
    private final ChatMessageRepository messageRepository;

    public StatsResponse getStats() {
        return StatsResponse.builder()
                .totalDocuments(documentRepository.count())
                .completedDocuments(documentRepository.countByStatus("COMPLETED"))
                .processingDocuments(documentRepository.countByStatus("PROCESSING"))
                .totalChunks(chunkRepository.count())
                .totalQuestions(messageRepository.totalQuestions())
                .totalTokensUsed(messageRepository.totalTokensUsed())
                .averageResponseTimeMs(messageRepository.averageResponseTimeMs())
                .build();
    }
}
