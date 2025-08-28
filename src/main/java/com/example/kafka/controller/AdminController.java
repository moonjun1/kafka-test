package com.example.kafka.controller;

import com.example.kafka.entity.Poll;
import com.example.kafka.service.VoteService;
import com.example.kafka.service.ChatService;
import com.example.kafka.service.RedisService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@Slf4j
@CrossOrigin(origins = "*")
public class AdminController {
    
    private final VoteService voteService;
    private final ChatService chatService;
    private final RedisService redisService;
    
    @GetMapping("/dashboard")
    public ResponseEntity<Map<String, Object>> getDashboard() {
        Map<String, Object> dashboard = new HashMap<>();
        
        try {
            List<Poll> polls = voteService.getActivePolls();
            
            // 전체 통계
            long totalPolls = polls.size();
            long totalVotes = polls.stream()
                .flatMap(poll -> poll.getOptions().stream())
                .mapToLong(option -> option.getVoteCount())
                .sum();
            
            long totalActiveUsers = polls.stream()
                .mapToLong(poll -> redisService.getActiveUserCount(poll.getId()))
                .sum();
            
            long totalChatMessages = polls.stream()
                .mapToLong(poll -> chatService.getChatCount(poll.getId()))
                .sum();
            
            dashboard.put("totalPolls", totalPolls);
            dashboard.put("totalVotes", totalVotes);
            dashboard.put("totalActiveUsers", totalActiveUsers);
            dashboard.put("totalChatMessages", totalChatMessages);
            
            // 투표별 상세 정보
            List<Map<String, Object>> pollDetails = polls.stream()
                .map(poll -> {
                    Map<String, Object> detail = new HashMap<>();
                    detail.put("id", poll.getId());
                    detail.put("title", poll.getTitle());
                    detail.put("description", poll.getDescription());
                    detail.put("createdAt", poll.getCreatedAt());
                    detail.put("active", poll.getActive());
                    
                    long pollVotes = poll.getOptions().stream()
                        .mapToLong(option -> option.getVoteCount())
                        .sum();
                    detail.put("totalVotes", pollVotes);
                    
                    detail.put("activeUsers", redisService.getActiveUserCount(poll.getId()));
                    detail.put("chatMessages", chatService.getChatCount(poll.getId()));
                    detail.put("options", poll.getOptions());
                    
                    return detail;
                })
                .toList();
            
            dashboard.put("polls", pollDetails);
            dashboard.put("timestamp", System.currentTimeMillis());
            
            return ResponseEntity.ok(dashboard);
            
        } catch (Exception e) {
            log.error("관리자 대시보드 데이터 조회 실패", e);
            return ResponseEntity.internalServerError()
                .body(Map.of("error", "대시보드 데이터를 불러오는데 실패했습니다."));
        }
    }
    
    @PostMapping("/polls/{pollId}/toggle")
    public ResponseEntity<Map<String, Object>> togglePoll(@PathVariable Long pollId) {
        try {
            Poll poll = voteService.getPollById(pollId);
            if (poll == null) {
                return ResponseEntity.notFound().build();
            }
            
            // 투표 활성화/비활성화 토글 (여기서는 간단히 구현)
            boolean newStatus = !poll.getActive();
            
            return ResponseEntity.ok(Map.of(
                "pollId", pollId,
                "active", newStatus,
                "message", newStatus ? "투표가 활성화되었습니다." : "투표가 비활성화되었습니다."
            ));
            
        } catch (Exception e) {
            log.error("투표 상태 변경 실패: pollId={}", pollId, e);
            return ResponseEntity.internalServerError()
                .body(Map.of("error", "투표 상태 변경에 실패했습니다."));
        }
    }
    
    @GetMapping("/system/health")
    public ResponseEntity<Map<String, Object>> getSystemHealth() {
        Map<String, Object> health = new HashMap<>();
        
        try {
            // 시스템 상태 확인 (간단한 버전)
            health.put("status", "UP");
            health.put("timestamp", System.currentTimeMillis());
            health.put("uptime", System.currentTimeMillis()); // 실제로는 애플리케이션 시작 시간으로부터 계산
            
            // JVM 메모리 정보
            Runtime runtime = Runtime.getRuntime();
            Map<String, Object> memory = new HashMap<>();
            memory.put("total", runtime.totalMemory());
            memory.put("free", runtime.freeMemory());
            memory.put("used", runtime.totalMemory() - runtime.freeMemory());
            memory.put("max", runtime.maxMemory());
            health.put("memory", memory);
            
            return ResponseEntity.ok(health);
            
        } catch (Exception e) {
            log.error("시스템 상태 확인 실패", e);
            health.put("status", "DOWN");
            health.put("error", e.getMessage());
            return ResponseEntity.internalServerError().body(health);
        }
    }
}