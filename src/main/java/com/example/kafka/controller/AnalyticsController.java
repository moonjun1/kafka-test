package com.example.kafka.controller;

import com.example.kafka.service.AnalyticsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.Map;

@RestController
@RequestMapping("/api/analytics")
@RequiredArgsConstructor
@Slf4j
@CrossOrigin(origins = "*")
public class AnalyticsController {
    
    private final AnalyticsService analyticsService;
    
    @GetMapping("/polls/{pollId}/participation")
    public ResponseEntity<Map<String, Object>> getParticipationAnalysis(@PathVariable Long pollId) {
        try {
            Map<String, Object> analysis = analyticsService.getParticipationAnalysis(pollId);
            return ResponseEntity.ok(analysis);
        } catch (Exception e) {
            log.error("투표 참여율 분석 실패: pollId={}", pollId, e);
            return ResponseEntity.internalServerError().build();
        }
    }
    
    @GetMapping("/polls/{pollId}/behavior")
    public ResponseEntity<Map<String, Object>> getUserBehaviorAnalysis(@PathVariable Long pollId) {
        try {
            Map<String, Object> analysis = analyticsService.getUserBehaviorAnalysis(pollId);
            return ResponseEntity.ok(analysis);
        } catch (Exception e) {
            log.error("사용자 행동 분석 실패: pollId={}", pollId, e);
            return ResponseEntity.internalServerError().build();
        }
    }
    
    @GetMapping("/polls/{pollId}/trends")
    public ResponseEntity<Map<String, Object>> getVoteTrendAnalysis(@PathVariable Long pollId) {
        try {
            Map<String, Object> analysis = analyticsService.getVoteTrendAnalysis(pollId);
            return ResponseEntity.ok(analysis);
        } catch (Exception e) {
            log.error("투표 트렌드 분석 실패: pollId={}", pollId, e);
            return ResponseEntity.internalServerError().build();
        }
    }
    
    @GetMapping("/system/stats")
    public ResponseEntity<Map<String, Object>> getSystemStatistics() {
        try {
            Map<String, Object> stats = analyticsService.getSystemStatistics();
            return ResponseEntity.ok(stats);
        } catch (Exception e) {
            log.error("시스템 통계 조회 실패", e);
            return ResponseEntity.internalServerError().build();
        }
    }
    
    @GetMapping("/system/period")
    public ResponseEntity<Map<String, Object>> getPeriodStatistics(
            @RequestParam String startDate,
            @RequestParam String endDate) {
        try {
            LocalDateTime start = LocalDateTime.parse(startDate + "T00:00:00");
            LocalDateTime end = LocalDateTime.parse(endDate + "T23:59:59");
            
            Map<String, Object> stats = analyticsService.getPeriodStatistics(start, end);
            return ResponseEntity.ok(stats);
        } catch (Exception e) {
            log.error("기간별 통계 조회 실패: {} ~ {}", startDate, endDate, e);
            return ResponseEntity.badRequest().build();
        }
    }
}