package com.example.kafka.controller;

import com.example.kafka.entity.Poll;
import com.example.kafka.entity.VoteRecord;
import com.example.kafka.service.VoteService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/votes")
@RequiredArgsConstructor
@Slf4j
@CrossOrigin(origins = "*")
public class VoteController {
    
    private final VoteService voteService;
    
    @GetMapping("/polls")
    public ResponseEntity<List<Poll>> getActivePolls() {
        List<Poll> polls = voteService.getActivePolls();
        return ResponseEntity.ok(polls);
    }
    
    @GetMapping("/polls/{pollId}")
    public ResponseEntity<Poll> getPoll(@PathVariable Long pollId) {
        Poll poll = voteService.getPollById(pollId);
        if (poll == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(poll);
    }
    
    @PostMapping("/polls")
    public ResponseEntity<Poll> createPoll(@RequestBody Map<String, Object> request) {
        String title = (String) request.get("title");
        String description = (String) request.get("description");
        List<String> options = (List<String>) request.get("options");
        
        // 종료 시간 파싱 (선택사항)
        java.time.LocalDateTime endsAt = null;
        if (request.containsKey("endsAt") && request.get("endsAt") != null) {
            try {
                String endsAtStr = (String) request.get("endsAt");
                endsAt = java.time.LocalDateTime.parse(endsAtStr);
            } catch (Exception e) {
                log.warn("종료 시간 파싱 실패: {}", request.get("endsAt"));
            }
        }
        
        // 이미지 URL 확인 (선택사항)
        String imageUrl = (String) request.get("imageUrl");
        
        Poll poll;
        if (imageUrl != null && !imageUrl.trim().isEmpty()) {
            poll = voteService.createPollWithImage(title, description, options, endsAt, imageUrl);
        } else {
            poll = voteService.createPoll(title, description, options, endsAt);
        }
        
        return ResponseEntity.ok(poll);
    }
    
    @PostMapping("/polls/advanced")
    public ResponseEntity<Poll> createAdvancedPoll(@RequestBody Map<String, Object> request) {
        String title = (String) request.get("title");
        String description = (String) request.get("description");
        List<String> options = (List<String>) request.get("options");
        
        // 종료 시간 파싱
        java.time.LocalDateTime endsAt = null;
        if (request.containsKey("endsAt") && request.get("endsAt") != null) {
            try {
                String endsAtStr = (String) request.get("endsAt");
                endsAt = java.time.LocalDateTime.parse(endsAtStr);
            } catch (Exception e) {
                log.warn("종료 시간 파싱 실패: {}", request.get("endsAt"));
            }
        }
        
        // 이미지 URL
        String imageUrl = (String) request.get("imageUrl");
        
        // 투표 타입
        String pollTypeStr = (String) request.getOrDefault("pollType", "SINGLE_CHOICE");
        Poll.PollType pollType = Poll.PollType.valueOf(pollTypeStr);
        
        // 고급 설정들
        Integer maxSelections = request.containsKey("maxSelections") ? 
            ((Number) request.get("maxSelections")).intValue() : null;
        Integer minSelections = request.containsKey("minSelections") ? 
            ((Number) request.get("minSelections")).intValue() : null;
        Boolean isAnonymous = (Boolean) request.getOrDefault("isAnonymous", false);
        Boolean resultsVisible = (Boolean) request.getOrDefault("resultsVisible", true);
        Boolean showResultsAfterVote = (Boolean) request.getOrDefault("showResultsAfterVote", true);
        
        Poll poll = voteService.createAdvancedPoll(title, description, options, endsAt, imageUrl, 
                                                   pollType, maxSelections, minSelections, 
                                                   isAnonymous, resultsVisible, showResultsAfterVote);
        
        return ResponseEntity.ok(poll);
    }
    
    @PostMapping("/polls/{pollId}/vote")
    public ResponseEntity<Map<String, String>> vote(
            @PathVariable Long pollId,
            @RequestBody Map<String, Object> request) {
        
        try {
            Long optionId = Long.valueOf(request.get("optionId").toString());
            String userId = (String) request.get("userId");
            
            log.info("투표 요청 수신: pollId={}, optionId={}, userId={}", pollId, optionId, userId);
            
            voteService.castVote(pollId, optionId, userId);
            
            return ResponseEntity.ok(Map.of(
                "message", "투표가 성공적으로 처리되었습니다.",
                "status", "success"
            ));
            
        } catch (IllegalStateException e) {
            log.warn("투표 처리 실패: {}", e.getMessage());
            return ResponseEntity.badRequest().body(Map.of(
                "message", e.getMessage(),
                "status", "error"
            ));
            
        } catch (Exception e) {
            log.error("투표 처리 중 예상치 못한 오류", e);
            return ResponseEntity.internalServerError().body(Map.of(
                "message", "투표 처리 중 오류가 발생했습니다.",
                "status", "error"
            ));
        }
    }
    
    @GetMapping("/polls/{pollId}/status")
    public ResponseEntity<Map<String, Object>> getPollStatus(
            @PathVariable Long pollId,
            @RequestParam(required = false) String userId) {
        
        Map<String, Object> status = Map.of(
            "pollId", pollId,
            "activeUsers", voteService.getActiveUserCount(pollId),
            "hasVoted", userId != null ? voteService.hasUserVoted(userId, pollId) : false,
            "userVote", userId != null ? voteService.getUserVote(userId, pollId) : null,
            "timeUntilExpiry", voteService.getTimeUntilExpiry(pollId),
            "isExpired", voteService.isPollExpired(pollId)
        );
        
        return ResponseEntity.ok(status);
    }
    
    @PostMapping("/polls/{pollId}/vote/multiple")
    public ResponseEntity<Map<String, String>> voteMultiple(
            @PathVariable Long pollId,
            @RequestBody Map<String, Object> request,
            jakarta.servlet.http.HttpServletRequest httpRequest) {
        
        try {
            List<Long> optionIds = ((List<Number>) request.get("optionIds")).stream()
                .map(Number::longValue)
                .collect(java.util.stream.Collectors.toList());
            String userId = (String) request.get("userId");
            String userNickname = (String) request.get("userNickname");
            String userIp = httpRequest.getRemoteAddr();
            
            log.info("다중 선택 투표 요청 수신: pollId={}, optionIds={}, userId={}", pollId, optionIds, userId);
            
            voteService.castMultipleVotes(pollId, optionIds, userId, userNickname, userIp);
            
            return ResponseEntity.ok(Map.of(
                "message", "투표가 성공적으로 처리되었습니다!",
                "status", "success"
            ));
            
        } catch (IllegalStateException e) {
            log.warn("다중 선택 투표 실패: {}", e.getMessage());
            return ResponseEntity.badRequest().body(Map.of(
                "message", e.getMessage(),
                "status", "error"
            ));
            
        } catch (Exception e) {
            log.error("다중 선택 투표 처리 중 예상치 못한 오류", e);
            return ResponseEntity.internalServerError().body(Map.of(
                "message", "투표 처리 중 오류가 발생했습니다.",
                "status", "error"
            ));
        }
    }
    
    @PostMapping("/polls/{pollId}/vote/weighted")
    public ResponseEntity<Map<String, String>> voteWeighted(
            @PathVariable Long pollId,
            @RequestBody Map<String, Object> request,
            jakarta.servlet.http.HttpServletRequest httpRequest) {
        
        try {
            Long optionId = Long.valueOf(request.get("optionId").toString());
            String userId = (String) request.get("userId");
            String userNickname = (String) request.get("userNickname");
            Integer rating = ((Number) request.get("rating")).intValue();
            String userIp = httpRequest.getRemoteAddr();
            
            log.info("가중치 투표 요청 수신: pollId={}, optionId={}, userId={}, rating={}", pollId, optionId, userId, rating);
            
            voteService.castWeightedVote(pollId, optionId, userId, userNickname, userIp, rating);
            
            return ResponseEntity.ok(Map.of(
                "message", "평가가 성공적으로 처리되었습니다!",
                "status", "success"
            ));
            
        } catch (IllegalStateException e) {
            log.warn("가중치 투표 실패: {}", e.getMessage());
            return ResponseEntity.badRequest().body(Map.of(
                "message", e.getMessage(),
                "status", "error"
            ));
            
        } catch (Exception e) {
            log.error("가중치 투표 처리 중 예상치 못한 오류", e);
            return ResponseEntity.internalServerError().body(Map.of(
                "message", "투표 처리 중 오류가 발생했습니다.",
                "status", "error"
            ));
        }
    }
    
    @GetMapping("/polls/{pollId}/results")
    public ResponseEntity<Poll> getPollResults(
            @PathVariable Long pollId,
            @RequestParam(required = false) String userId) {
        
        Poll poll = voteService.getPollWithResults(pollId, userId);
        if (poll == null) {
            return ResponseEntity.notFound().build();
        }
        
        return ResponseEntity.ok(poll);
    }
    
    @GetMapping("/polls/{pollId}/history")
    public ResponseEntity<List<VoteRecord>> getUserVoteHistory(
            @PathVariable Long pollId,
            @RequestParam String userId) {
        
        List<VoteRecord> history = voteService.getUserVoteHistory(userId, pollId);
        return ResponseEntity.ok(history);
    }
}