package com.example.kafka.service;

import com.example.kafka.entity.Poll;
import com.example.kafka.repository.PollRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class PollSchedulerService {
    
    private final PollRepository pollRepository;
    private final SimpMessagingTemplate messagingTemplate;
    private final ChatService chatService;
    private final NotificationService notificationService;
    
    // 매분 실행되는 스케줄러 - 투표 자동 마감 체크
    @Scheduled(fixedRate = 60000) // 1분마다 실행
    @Transactional
    public void checkExpiredPolls() {
        log.debug("투표 만료 체크 실행...");
        
        List<Poll> expiredPolls = pollRepository.findExpiredActivePolls(LocalDateTime.now());
        
        for (Poll poll : expiredPolls) {
            log.info("투표 자동 마감: pollId={}, title={}", poll.getId(), poll.getTitle());
            
            // 투표 비활성화
            poll.setActive(false);
            pollRepository.save(poll);
            
            // 시스템 메시지 전송
            chatService.sendSystemMessage(poll.getId(), 
                "🔔 투표가 자동으로 마감되었습니다. 최종 결과를 확인하세요!");
            
            // WebSocket으로 마감 알림 브로드캐스트
            broadcastPollClosed(poll);
            
            // 투표 종료 알림 생성
            notificationService.notifyPollEnded(poll);
        }
    }
    
    // 투표 마감 알림 브로드캐스트
    private void broadcastPollClosed(Poll poll) {
        try {
            Map<String, Object> closedEvent = Map.of(
                "type", "POLL_CLOSED",
                "pollId", poll.getId(),
                "title", poll.getTitle(),
                "timestamp", System.currentTimeMillis()
            );
            
            messagingTemplate.convertAndSend("/topic/poll-closed/" + poll.getId(), closedEvent);
            log.info("투표 마감 알림 브로드캐스트 완료: pollId={}", poll.getId());
            
        } catch (Exception e) {
            log.error("투표 마감 알림 브로드캐스트 실패", e);
        }
    }
    
    // 투표 마감 임박 알림 (30분, 5분 전)
    @Scheduled(fixedRate = 300000) // 5분마다 실행
    public void checkSoonToExpirePolls() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime thirtyMinutesLater = now.plusMinutes(30);
        LocalDateTime fiveMinutesLater = now.plusMinutes(5);
        
        // 30분 후 마감 예정 투표
        List<Poll> soonToExpire30 = pollRepository.findPollsEndingBetween(now, thirtyMinutesLater);
        for (Poll poll : soonToExpire30) {
            chatService.sendSystemMessage(poll.getId(), 
                "⏰ 투표 마감까지 30분 남았습니다!");
        }
        
        // 5분 후 마감 예정 투표  
        List<Poll> soonToExpire5 = pollRepository.findPollsEndingBetween(now, fiveMinutesLater);
        for (Poll poll : soonToExpire5) {
            chatService.sendSystemMessage(poll.getId(), 
                "🚨 투표 마감까지 5분 남았습니다! 서둘러 참여하세요!");
        }
    }
}