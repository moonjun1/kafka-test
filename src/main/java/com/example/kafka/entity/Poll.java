package com.example.kafka.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Entity
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Poll {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(nullable = false)
    private String title;
    
    private String description;
    
    @Column(name = "created_at")
    private LocalDateTime createdAt;
    
    @Column(name = "ends_at")
    private LocalDateTime endsAt;
    
    private Boolean active = true;
    
    @Column(name = "image_url")
    private String imageUrl;
    
    @Enumerated(EnumType.STRING)
    @Column(name = "poll_type", nullable = false)
    private PollType pollType = PollType.SINGLE_CHOICE;
    
    @Column(name = "max_selections")
    private Integer maxSelections;
    
    @Column(name = "min_selections")
    private Integer minSelections = 1;
    
    @Column(name = "is_anonymous", nullable = false)
    private Boolean isAnonymous = false;
    
    @Column(name = "results_visible", nullable = false)
    private Boolean resultsVisible = true;
    
    @Column(name = "show_results_after_vote", nullable = false)
    private Boolean showResultsAfterVote = true;
    
    @OneToMany(mappedBy = "poll", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private List<PollOption> options;
    
    public enum PollType {
        SINGLE_CHOICE,    // 단일 선택
        MULTIPLE_CHOICE,  // 다중 선택
        WEIGHTED_RATING   // 가중치 평가 (1-5점)
    }
    
    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}