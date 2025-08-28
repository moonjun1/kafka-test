package com.example.kafka.repository;

import com.example.kafka.entity.Poll;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface PollRepository extends JpaRepository<Poll, Long> {
    
    List<Poll> findByActiveTrue();
    
    long countByActiveTrue();
    
    @Query("SELECT p FROM Poll p LEFT JOIN FETCH p.options WHERE p.id = :id")
    Poll findByIdWithOptions(@Param("id") Long id);
    
    @Query("SELECT p FROM Poll p WHERE p.active = true AND p.endsAt IS NOT NULL AND p.endsAt <= :currentTime")
    List<Poll> findExpiredActivePolls(@Param("currentTime") LocalDateTime currentTime);
    
    @Query("SELECT p FROM Poll p WHERE p.active = true AND p.endsAt IS NOT NULL AND p.endsAt BETWEEN :startTime AND :endTime")
    List<Poll> findPollsEndingBetween(@Param("startTime") LocalDateTime startTime, @Param("endTime") LocalDateTime endTime);
    
    @Query("SELECT p FROM Poll p WHERE p.active = true AND p.endsAt IS NOT NULL AND p.endsAt > :currentTime")
    List<Poll> findActivePolls(@Param("currentTime") LocalDateTime currentTime);
}