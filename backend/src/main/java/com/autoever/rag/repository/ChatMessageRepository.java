package com.autoever.rag.repository;

import com.autoever.rag.model.ChatMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {

    List<ChatMessage> findBySessionIdOrderByCreatedAtAsc(UUID sessionId);

    @Query("SELECT COALESCE(SUM(m.tokensUsed), 0) FROM ChatMessage m")
    long totalTokensUsed();

    @Query("SELECT COALESCE(AVG(m.responseTimeMs), 0) FROM ChatMessage m WHERE m.role = 'assistant'")
    double averageResponseTimeMs();

    @Query("SELECT COUNT(m) FROM ChatMessage m WHERE m.role = 'user'")
    long totalQuestions();
}
