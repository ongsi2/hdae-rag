package com.autoever.rag.dto;

import lombok.*;

@Getter @Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DocumentUploadResponse {
    private Long documentId;
    private String filename;
    private Long fileSize;
    private Integer totalChunks;
    private String status;
}
