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
@Table(name = "users")
public class User {
    
    @Id
    private String id; // UUID 형태의 사용자 ID
    
    @Column(nullable = false)
    private String nickname;
    
    @Column(name = "avatar_url")
    private String avatarUrl;
    
    @Column(name = "avatar_type")
    @Enumerated(EnumType.STRING)
    private AvatarType avatarType = AvatarType.DEFAULT;
    
    @Column(name = "created_at")
    private LocalDateTime createdAt;
    
    @Column(name = "last_active")
    private LocalDateTime lastActive;
    
    private Boolean active = true;
    
    public enum AvatarType {
        DEFAULT,    // 기본 아바타 (이모지)
        UPLOADED,   // 업로드한 이미지
        GENERATED   // 자동 생성된 아바타
    }
    
    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        lastActive = LocalDateTime.now();
    }
    
    @PreUpdate
    protected void onUpdate() {
        lastActive = LocalDateTime.now();
    }
}