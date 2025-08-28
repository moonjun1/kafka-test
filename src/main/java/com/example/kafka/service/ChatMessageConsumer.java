package com.example.kafka.service;

import com.example.kafka.dto.ChatMessageDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class ChatMessageConsumer {
    
    private final SimpMessagingTemplate messagingTemplate;
    
    @KafkaListener(topics = "chat-messages", groupId = "chat-group")
    public void handleChatMessage(ChatMessageDto chatMessage) {
        log.info("채팅 메시지 이벤트 수신: {}", chatMessage);
        
        try {
            // WebSocket으로 실시간 브로드캐스트
            messagingTemplate.convertAndSend(
                "/topic/chat/" + chatMessage.getPollId(), 
                chatMessage
            );
            
            log.info("WebSocket 채팅 메시지 브로드캐스트 완료: pollId={}", chatMessage.getPollId());
            
        } catch (Exception e) {
            log.error("채팅 메시지 처리 중 오류 발생", e);
        }
    }
}