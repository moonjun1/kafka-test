package com.example.kafka.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Notification {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(nullable = false)
    private String userId;
    
    @Column(nullable = false)
    private String title;
    
    @Column(columnDefinition = "TEXT")
    private String message;
    
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private NotificationType type;
    
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private NotificationStatus status = NotificationStatus.UNREAD;
    
    @Column(name = "created_at")
    private LocalDateTime createdAt;
    
    @Column(name = "read_at")
    private LocalDateTime readAt;
    
    private String email;
    
    @Column(name = "poll_id")
    private Long pollId;
    
    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
    
    public enum NotificationType {
        VOTE_CREATED,       // 새 투표 생성
        VOTE_ENDED,         // 투표 종료
        VOTE_RESULT,        // 투표 결과
        POLL_REMINDER,      // 투표 참여 알림
        SYSTEM_ANNOUNCEMENT // 시스템 공지
    }
    
    public enum NotificationStatus {
        UNREAD,    // 읽지 않음
        READ,      // 읽음
        SENT,      // 이메일 발송됨
        FAILED     // 발송 실패
    }
}