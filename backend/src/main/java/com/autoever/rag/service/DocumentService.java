package com.autoever.rag.service;

import com.autoever.rag.dto.DocumentUploadResponse;
import com.autoever.rag.model.Document;
import com.autoever.rag.model.DocumentChunk;
import com.autoever.rag.repository.DocumentChunkRepository;
import com.autoever.rag.repository.DocumentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

@Service
@RequiredArgsConstructor
@Slf4j
public class DocumentService {

    private final DocumentRepository documentRepository;
    private final DocumentChunkRepository chunkRepository;
    private final EmbeddingService embeddingService;

    @Value("${rag.chunk-size}")
    private int chunkSize;

    @Value("${rag.chunk-overlap}")
    private int chunkOverlap;

    public DocumentUploadResponse uploadDocument(MultipartFile file) throws IOException {
        // Save document metadata
        Document document = Document.builder()
                .filename(file.getOriginalFilename())
                .fileSize(file.getSize())
                .status("PROCESSING")
                .build();
        document = documentRepository.save(document);

        // Extract text from PDF
        String text = extractText(file);

        // Split into chunks
        List<String> chunks = splitIntoChunks(text);

        document.setTotalChunks(chunks.size());
        documentRepository.save(document);

        // Process chunks asynchronously
        processChunksAsync(document, chunks);

        return DocumentUploadResponse.builder()
                .documentId(document.getId())
                .filename(document.getFilename())
                .fileSize(document.getFileSize())
                .totalChunks(chunks.size())
                .status("PROCESSING")
                .build();
    }

    @Async("embeddingExecutor")
    public void processChunksAsync(Document document, List<String> chunks) {
        try {
            List<CompletableFuture<Void>> futures = new ArrayList<>();

            for (int i = 0; i < chunks.size(); i++) {
                final int index = i;
                final String chunkContent = chunks.get(i);

                CompletableFuture<Void> future = embeddingService.generateEmbedding(chunkContent)
                        .thenAccept(embedding -> {
                            DocumentChunk chunk = DocumentChunk.builder()
                                    .document(document)
                                    .chunkIndex(index)
                                    .content(chunkContent)
                                    .embedding(embeddingService.embeddingToString(embedding))
                                    .build();
                            chunkRepository.save(chunk);
                        });
                futures.add(future);
            }

            CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();

            document.setStatus("COMPLETED");
            documentRepository.save(document);
            log.info("Document {} processed successfully with {} chunks", document.getId(), chunks.size());
        } catch (Exception e) {
            document.setStatus("FAILED");
            documentRepository.save(document);
            log.error("Failed to process document {}", document.getId(), e);
        }
    }

    public List<Document> getAllDocuments() {
        return documentRepository.findAllByOrderByCreatedAtDesc();
    }

    public Document getDocument(Long id) {
        return documentRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Document not found: " + id));
    }

    public void deleteDocument(Long id) {
        documentRepository.deleteById(id);
    }

    private String extractText(MultipartFile file) throws IOException {
        try (PDDocument pdf = Loader.loadPDF(file.getBytes())) {
            PDFTextStripper stripper = new PDFTextStripper();
            return stripper.getText(pdf);
        }
    }

    List<String> splitIntoChunks(String text) {
        List<String> chunks = new ArrayList<>();
        String[] words = text.split("\\s+");

        if (words.length <= chunkSize) {
            chunks.add(text.trim());
            return chunks;
        }

        int start = 0;
        while (start < words.length) {
            int end = Math.min(start + chunkSize, words.length);
            StringBuilder chunk = new StringBuilder();
            for (int i = start; i < end; i++) {
                if (i > start) chunk.append(" ");
                chunk.append(words[i]);
            }
            chunks.add(chunk.toString().trim());

            start += chunkSize - chunkOverlap;
        }

        return chunks;
    }
}
