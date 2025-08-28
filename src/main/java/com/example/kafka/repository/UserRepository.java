package com.example.kafka.repository;

import com.example.kafka.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, String> {
    
    Optional<User> findByNickname(String nickname);
    
    boolean existsByNickname(String nickname);
    
    @Query("SELECT u FROM User u WHERE u.active = true AND u.lastActive >= :since")
    List<User> findActiveUsersSince(@Param("since") LocalDateTime since);
    
    @Query("SELECT COUNT(u) FROM User u WHERE u.active = true AND u.lastActive >= :since")
    long countActiveUsersSince(@Param("since") LocalDateTime since);
}