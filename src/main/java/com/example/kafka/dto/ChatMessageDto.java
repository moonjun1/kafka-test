package com.example.kafka.dto;

import com.example.kafka.entity.ChatMessage;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ChatMessageDto {
    private String messageType;
    private Long pollId;
    private String userId;
    private String username;
    private String message;
    private LocalDateTime timestamp;
    
    public static ChatMessageDto from(ChatMessage chatMessage) {
        return new ChatMessageDto(
            chatMessage.getMessageType().name(),
            chatMessage.getPollId(),
            chatMessage.getUserId(),
            chatMessage.getUsername(),
            chatMessage.getMessage(),
            chatMessage.getCreatedAt()
        );
    }
}