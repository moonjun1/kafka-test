package com.example.kafka.service;

import com.example.kafka.dto.VoteEvent;
import com.example.kafka.entity.Poll;
import com.example.kafka.repository.PollOptionRepository;
import com.example.kafka.repository.PollRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class VoteEventConsumer {
    
    private final PollOptionRepository pollOptionRepository;
    private final PollRepository pollRepository;
    private final SimpMessagingTemplate messagingTemplate;
    
    @KafkaListener(topics = "vote-events", groupId = "voting-group")
    @Transactional
    public void handleVoteEvent(VoteEvent voteEvent) {
        log.info("투표 이벤트 수신: {}", voteEvent);
        
        try {
            if ("VOTE_CAST".equals(voteEvent.getEventType())) {
                // 데이터베이스 업데이트
                pollOptionRepository.incrementVoteCount(voteEvent.getOptionId());
                log.info("투표 수 업데이트 완료: optionId={}", voteEvent.getOptionId());
                
                // 실시간 결과 브로드캐스트
                broadcastVoteUpdate(voteEvent.getPollId());
            }
        } catch (Exception e) {
            log.error("투표 이벤트 처리 중 오류 발생", e);
        }
    }
    
    private void broadcastVoteUpdate(Long pollId) {
        try {
            // 투표 결과 조회
            Poll poll = pollRepository.findByIdWithOptions(pollId);
            if (poll != null) {
                Map<String, Object> voteUpdate = new HashMap<>();
                voteUpdate.put("pollId", pollId);
                voteUpdate.put("timestamp", System.currentTimeMillis());
                voteUpdate.put("poll", poll);
                
                // WebSocket으로 실시간 브로드캐스트
                messagingTemplate.convertAndSend(
                    "/topic/vote-results/" + pollId, 
                    voteUpdate
                );
                
                log.info("실시간 투표 결과 브로드캐스트 완료: pollId={}", pollId);
            }
        } catch (Exception e) {
            log.error("투표 결과 브로드캐스트 중 오류 발생", e);
        }
    }
}