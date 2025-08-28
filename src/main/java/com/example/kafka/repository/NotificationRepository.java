package com.example.kafka.repository;

import com.example.kafka.entity.Notification;
import com.example.kafka.entity.Notification.NotificationStatus;
import com.example.kafka.entity.Notification.NotificationType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, Long> {
    
    List<Notification> findByUserIdOrderByCreatedAtDesc(String userId);
    
    List<Notification> findByUserIdAndStatusOrderByCreatedAtDesc(String userId, NotificationStatus status);
    
    List<Notification> findByTypeAndStatusOrderByCreatedAtDesc(NotificationType type, NotificationStatus status);
    
    int countByUserIdAndStatus(String userId, NotificationStatus status);
    
    @Modifying
    @Query("UPDATE Notification n SET n.status = :status, n.readAt = :readAt WHERE n.id = :id")
    void updateNotificationStatus(@Param("id") Long id, @Param("status") NotificationStatus status, @Param("readAt") LocalDateTime readAt);
    
    @Modifying
    @Query("UPDATE Notification n SET n.status = :status, n.readAt = :readAt WHERE n.userId = :userId AND n.status = :currentStatus")
    void markAllAsReadForUser(@Param("userId") String userId, @Param("status") NotificationStatus status, 
                             @Param("readAt") LocalDateTime readAt, @Param("currentStatus") NotificationStatus currentStatus);
    
    @Query("SELECT n FROM Notification n WHERE n.status = :status AND n.email IS NOT NULL ORDER BY n.createdAt ASC")
    List<Notification> findPendingEmailNotifications(@Param("status") NotificationStatus status);
    
    List<Notification> findByPollIdAndType(Long pollId, NotificationType type);
}