package com.example.kafka.repository;

import com.example.kafka.entity.ChatMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {
    
    @Query("SELECT c FROM ChatMessage c WHERE c.pollId = :pollId ORDER BY c.createdAt ASC")
    List<ChatMessage> findByPollIdOrderByCreatedAtAsc(@Param("pollId") Long pollId);
    
    @Query("SELECT c FROM ChatMessage c WHERE c.pollId = :pollId ORDER BY c.createdAt DESC")
    List<ChatMessage> findByPollIdOrderByCreatedAtDesc(@Param("pollId") Long pollId);
    
    @Query("SELECT COUNT(c) FROM ChatMessage c WHERE c.pollId = :pollId")
    Long countByPollId(@Param("pollId") Long pollId);
}