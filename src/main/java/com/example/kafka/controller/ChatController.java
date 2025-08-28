package com.example.kafka.controller;

import com.example.kafka.dto.ChatMessageDto;
import com.example.kafka.service.ChatService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Controller
@RequiredArgsConstructor
@Slf4j
@CrossOrigin(origins = "*")
public class ChatController {
    
    private final ChatService chatService;
    private final SimpMessagingTemplate messagingTemplate;
    
    @MessageMapping("/chat/{pollId}")
    public void sendMessage(@DestinationVariable Long pollId, @Payload Map<String, String> message) {
        String userId = message.get("userId");
        String username = message.get("username");
        String messageText = message.get("message");
        
        log.info("WebSocket 채팅 메시지 수신: pollId={}, userId={}, message={}", pollId, userId, messageText);
        
        chatService.sendMessage(pollId, userId, username, messageText);
    }
    
    @MessageMapping("/chat/join/{pollId}")
    public void userJoin(@DestinationVariable Long pollId, @Payload Map<String, String> user) {
        String userId = user.get("userId");
        String username = user.get("username");
        
        log.info("WebSocket 사용자 입장: pollId={}, userId={}, username={}", pollId, userId, username);
        
        chatService.userJoined(pollId, userId, username);
    }
    
    @GetMapping("/api/chat/{pollId}/messages")
    @ResponseBody
    public ResponseEntity<List<ChatMessageDto>> getChatMessages(@PathVariable Long pollId) {
        List<ChatMessageDto> messages = chatService.getChatMessages(pollId);
        return ResponseEntity.ok(messages);
    }
    
    @PostMapping("/api/chat/{pollId}/messages")
    @ResponseBody  
    public ResponseEntity<Map<String, String>> sendChatMessage(
            @PathVariable Long pollId,
            @RequestBody Map<String, String> request) {
        
        String userId = request.get("userId");
        String username = request.get("username");
        String message = request.get("message");
        
        chatService.sendMessage(pollId, userId, username, message);
        
        return ResponseEntity.ok(Map.of("message", "채팅 메시지가 전송되었습니다."));
    }
}