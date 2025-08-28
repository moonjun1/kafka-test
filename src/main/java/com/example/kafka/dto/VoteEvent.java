package com.example.kafka.dto;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class VoteEvent {
    private String eventType;
    private Long pollId;
    private Long optionId;
    private String userId;
    private LocalDateTime timestamp;
    private String sessionId;
}