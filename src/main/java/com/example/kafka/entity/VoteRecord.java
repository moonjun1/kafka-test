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
@Table(indexes = {
    @Index(name = "idx_vote_record_poll_user", columnList = "poll_id,user_id"),
    @Index(name = "idx_vote_record_created_at", columnList = "created_at")
})
public class VoteRecord {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "poll_id", nullable = false)
    private Poll poll;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "poll_option_id", nullable = false)
    private PollOption pollOption;
    
    @Column(name = "user_id", nullable = false)
    private String userId;
    
    @Column(name = "user_nickname")
    private String userNickname;
    
    @Column(name = "user_ip")
    private String userIp;
    
    @Column(name = "weight_value")
    private Integer weightValue; // 가중치 투표용 (1-5점)
    
    @Column(name = "created_at")
    private LocalDateTime createdAt;
    
    @Column(name = "device_info")
    private String deviceInfo;
    
    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}