package com.example.kafka.service;

import com.example.kafka.dto.ChatMessageDto;
import com.example.kafka.entity.ChatMessage;
import com.example.kafka.repository.ChatMessageRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ChatService {
    
    private final ChatMessageRepository chatMessageRepository;
    private final KafkaTemplate<String, ChatMessageDto> kafkaTemplate;
    private final UserService userService;
    
    private static final String CHAT_MESSAGES_TOPIC = "chat-messages";
    
    public List<ChatMessageDto> getChatMessages(Long pollId) {
        return chatMessageRepository.findByPollIdOrderByCreatedAtAsc(pollId)
                .stream()
                .map(ChatMessageDto::from)
                .collect(Collectors.toList());
    }
    
    public void sendMessage(Long pollId, String userId, String username, String message) {
        log.info("채팅 메시지 전송: pollId={}, userId={}, message={}", pollId, userId, message);
        
        // 데이터베이스에 저장
        ChatMessage chatMessage = new ChatMessage();
        chatMessage.setPollId(pollId);
        chatMessage.setUserId(userId);
        chatMessage.setUsername(username);
        chatMessage.setMessage(message);
        chatMessage.setMessageType(ChatMessage.MessageType.CHAT);
        chatMessage.setCreatedAt(LocalDateTime.now());
        
        chatMessage = chatMessageRepository.save(chatMessage);
        
        // Kafka로 이벤트 발행
        ChatMessageDto messageDto = ChatMessageDto.from(chatMessage);
        kafkaTemplate.send(CHAT_MESSAGES_TOPIC, String.valueOf(pollId), messageDto);
        
        log.info("채팅 메시지 Kafka 이벤트 발행 완료: {}", messageDto);
    }
    
    public void sendSystemMessage(Long pollId, String message) {
        log.info("시스템 메시지 전송: pollId={}, message={}", pollId, message);
        
        ChatMessage chatMessage = new ChatMessage();
        chatMessage.setPollId(pollId);
        chatMessage.setUserId("system");
        chatMessage.setUsername("시스템");
        chatMessage.setMessage(message);
        chatMessage.setMessageType(ChatMessage.MessageType.SYSTEM);
        chatMessage.setCreatedAt(LocalDateTime.now());
        
        chatMessage = chatMessageRepository.save(chatMessage);
        
        ChatMessageDto messageDto = ChatMessageDto.from(chatMessage);
        kafkaTemplate.send(CHAT_MESSAGES_TOPIC, String.valueOf(pollId), messageDto);
    }
    
    public void userJoined(Long pollId, String userId, String username) {
        log.info("사용자 입장: pollId={}, userId={}, username={}", pollId, userId, username);
        
        ChatMessage chatMessage = new ChatMessage();
        chatMessage.setPollId(pollId);
        chatMessage.setUserId(userId);
        chatMessage.setUsername(username);
        chatMessage.setMessage(username + "님이 입장했습니다.");
        chatMessage.setMessageType(ChatMessage.MessageType.USER_JOIN);
        chatMessage.setCreatedAt(LocalDateTime.now());
        
        chatMessage = chatMessageRepository.save(chatMessage);
        
        ChatMessageDto messageDto = ChatMessageDto.from(chatMessage);
        kafkaTemplate.send(CHAT_MESSAGES_TOPIC, String.valueOf(pollId), messageDto);
    }
    
    public Long getChatCount(Long pollId) {
        return chatMessageRepository.countByPollId(pollId);
    }
}