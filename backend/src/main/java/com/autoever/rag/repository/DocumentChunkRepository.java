package com.autoever.rag.repository;

import com.autoever.rag.model.DocumentChunk;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DocumentChunkRepository extends JpaRepository<DocumentChunk, Long> {

    List<DocumentChunk> findByDocumentId(Long documentId);

    @Query(value = """
            SELECT dc.id, dc.document_id, dc.chunk_index, dc.content, dc.embedding, dc.created_at
            FROM document_chunks dc
            ORDER BY dc.embedding <=> cast(:queryEmbedding as vector)
            LIMIT :topK
            """, nativeQuery = true)
    List<DocumentChunk> findSimilarChunks(
            @Param("queryEmbedding") String queryEmbedding,
            @Param("topK") int topK);

    long countByDocumentId(Long documentId);
}
