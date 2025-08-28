package com.example.kafka.service;

import com.example.kafka.entity.Notification;
import com.example.kafka.entity.Notification.NotificationStatus;
import com.example.kafka.entity.Notification.NotificationType;
import com.example.kafka.entity.Poll;
import com.example.kafka.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class NotificationService {
    
    private final NotificationRepository notificationRepository;
    private final EmailService emailService;
    
    public void createNotification(String userId, String title, String message, NotificationType type) {
        createNotification(userId, title, message, type, null, null);
    }
    
    public void createNotification(String userId, String title, String message, NotificationType type, String email, Long pollId) {
        Notification notification = new Notification();
        notification.setUserId(userId);
        notification.setTitle(title);
        notification.setMessage(message);
        notification.setType(type);
        notification.setStatus(NotificationStatus.UNREAD);
        notification.setEmail(email);
        notification.setPollId(pollId);
        
        notificationRepository.save(notification);
        log.info("알림 생성: userId={}, type={}, title={}", userId, type, title);
        
        // 이메일 발송이 요청된 경우
        if (email != null && !email.trim().isEmpty()) {
            try {
                emailService.sendNotificationEmail(email, title, message);
                notification.setStatus(NotificationStatus.SENT);
                notificationRepository.save(notification);
                log.info("이메일 알림 발송 성공: email={}, title={}", email, title);
            } catch (Exception e) {
                notification.setStatus(NotificationStatus.FAILED);
                notificationRepository.save(notification);
                log.error("이메일 알림 발송 실패: email={}, title={}", email, title, e);
            }
        }
    }
    
    public List<Notification> getUserNotifications(String userId) {
        return notificationRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }
    
    public List<Notification> getUnreadNotifications(String userId) {
        return notificationRepository.findByUserIdAndStatusOrderByCreatedAtDesc(userId, NotificationStatus.UNREAD);
    }
    
    public int getUnreadCount(String userId) {
        return notificationRepository.countByUserIdAndStatus(userId, NotificationStatus.UNREAD);
    }
    
    public void markAsRead(Long notificationId) {
        notificationRepository.updateNotificationStatus(notificationId, NotificationStatus.READ, LocalDateTime.now());
        log.info("알림 읽음 처리: notificationId={}", notificationId);
    }
    
    public void markAllAsRead(String userId) {
        notificationRepository.markAllAsReadForUser(userId, NotificationStatus.READ, LocalDateTime.now(), NotificationStatus.UNREAD);
        log.info("모든 알림 읽음 처리: userId={}", userId);
    }
    
    // 투표 생성 알림
    public void notifyPollCreated(Poll poll, String creatorEmail) {
        String title = "새 투표가 생성되었습니다!";
        String message = String.format("투표 '%s'가 생성되었습니다. 지금 참여해보세요!", poll.getTitle());
        
        // 생성자에게 알림
        createNotification("system", title, message, NotificationType.VOTE_CREATED, creatorEmail, poll.getId());
        
        // 시스템 전체 알림으로도 생성 (브로드캐스트용)
        createNotification("broadcast", title, message, NotificationType.VOTE_CREATED, null, poll.getId());
    }
    
    // 투표 종료 알림
    public void notifyPollEnded(Poll poll) {
        String title = "투표가 종료되었습니다";
        String message = String.format("투표 '%s'가 종료되었습니다. 결과를 확인해보세요!", poll.getTitle());
        
        // 시스템 전체 알림
        createNotification("broadcast", title, message, NotificationType.VOTE_ENDED, null, poll.getId());
        
        log.info("투표 종료 알림 생성: pollId={}, title={}", poll.getId(), poll.getTitle());
    }
    
    // 투표 결과 알림
    public void notifyPollResults(Poll poll, String userEmail) {
        String title = "투표 결과가 확정되었습니다";
        String message = String.format("투표 '%s'의 최종 결과를 확인할 수 있습니다.", poll.getTitle());
        
        if (userEmail != null) {
            createNotification("user", title, message, NotificationType.VOTE_RESULT, userEmail, poll.getId());
        } else {
            createNotification("broadcast", title, message, NotificationType.VOTE_RESULT, null, poll.getId());
        }
    }
    
    // 투표 참여 리마인더
    public void sendPollReminder(Poll poll, String userEmail) {
        String title = "투표 참여 알림";
        String message = String.format("투표 '%s'에 아직 참여하지 않으셨습니다. 참여해주세요!", poll.getTitle());
        
        createNotification("reminder", title, message, NotificationType.POLL_REMINDER, userEmail, poll.getId());
    }
    
    // 시스템 공지
    public void createSystemAnnouncement(String title, String message) {
        createNotification("system", title, message, NotificationType.SYSTEM_ANNOUNCEMENT, null, null);
        log.info("시스템 공지 생성: title={}", title);
    }
    
    // 대기 중인 이메일 알림 처리
    public void processPendingEmailNotifications() {
        List<Notification> pendingNotifications = notificationRepository.findPendingEmailNotifications(NotificationStatus.UNREAD);
        
        for (Notification notification : pendingNotifications) {
            if (notification.getEmail() != null) {
                try {
                    emailService.sendNotificationEmail(notification.getEmail(), notification.getTitle(), notification.getMessage());
                    notification.setStatus(NotificationStatus.SENT);
                    log.info("대기 이메일 발송 성공: email={}", notification.getEmail());
                } catch (Exception e) {
                    notification.setStatus(NotificationStatus.FAILED);
                    log.error("대기 이메일 발송 실패: email={}", notification.getEmail(), e);
                }
                notificationRepository.save(notification);
            }
        }
    }
}