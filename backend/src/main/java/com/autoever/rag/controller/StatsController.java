package com.autoever.rag.controller;

import com.autoever.rag.dto.StatsResponse;
import com.autoever.rag.service.StatsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/stats")
@RequiredArgsConstructor
@Tag(name = "Stats", description = "서비스 통계 API")
public class StatsController {

    private final StatsService statsService;

    @GetMapping
    @Operation(summary = "서비스 통계 조회", description = "문서 수, 질문 수, 토큰 사용량, 평균 응답시간 등 통계를 반환합니다.")
    public ResponseEntity<StatsResponse> getStats() {
        return ResponseEntity.ok(statsService.getStats());
    }
}
