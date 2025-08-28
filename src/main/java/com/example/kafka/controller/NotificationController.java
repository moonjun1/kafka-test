package com.example.kafka.controller;

import com.example.kafka.entity.Notification;
import com.example.kafka.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
@Slf4j
@CrossOrigin(origins = "*")
public class NotificationController {
    
    private final NotificationService notificationService;
    
    @GetMapping("/{userId}")
    public ResponseEntity<List<Notification>> getUserNotifications(@PathVariable String userId) {
        List<Notification> notifications = notificationService.getUserNotifications(userId);
        return ResponseEntity.ok(notifications);
    }
    
    @GetMapping("/{userId}/unread")
    public ResponseEntity<List<Notification>> getUnreadNotifications(@PathVariable String userId) {
        List<Notification> notifications = notificationService.getUnreadNotifications(userId);
        return ResponseEntity.ok(notifications);
    }
    
    @GetMapping("/{userId}/count")
    public ResponseEntity<Map<String, Integer>> getUnreadCount(@PathVariable String userId) {
        int count = notificationService.getUnreadCount(userId);
        Map<String, Integer> response = new HashMap<>();
        response.put("unreadCount", count);
        return ResponseEntity.ok(response);
    }
    
    @PostMapping("/{notificationId}/read")
    public ResponseEntity<Map<String, String>> markAsRead(@PathVariable Long notificationId) {
        try {
            notificationService.markAsRead(notificationId);
            Map<String, String> response = new HashMap<>();
            response.put("status", "success");
            response.put("message", "알림이 읽음으로 표시되었습니다.");
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("알림 읽음 처리 실패: notificationId={}", notificationId, e);
            Map<String, String> response = new HashMap<>();
            response.put("status", "error");
            response.put("message", "알림 읽음 처리에 실패했습니다.");
            return ResponseEntity.internalServerError().body(response);
        }
    }
    
    @PostMapping("/{userId}/read-all")
    public ResponseEntity<Map<String, String>> markAllAsRead(@PathVariable String userId) {
        try {
            notificationService.markAllAsRead(userId);
            Map<String, String> response = new HashMap<>();
            response.put("status", "success");
            response.put("message", "모든 알림이 읽음으로 표시되었습니다.");
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("전체 알림 읽음 처리 실패: userId={}", userId, e);
            Map<String, String> response = new HashMap<>();
            response.put("status", "error");
            response.put("message", "알림 읽음 처리에 실패했습니다.");
            return ResponseEntity.internalServerError().body(response);
        }
    }
    
    @PostMapping("/system/announcement")
    public ResponseEntity<Map<String, String>> createSystemAnnouncement(@RequestBody Map<String, String> request) {
        try {
            String title = request.get("title");
            String message = request.get("message");
            
            if (title == null || title.trim().isEmpty()) {
                Map<String, String> response = new HashMap<>();
                response.put("status", "error");
                response.put("message", "제목은 필수입니다.");
                return ResponseEntity.badRequest().body(response);
            }
            
            notificationService.createSystemAnnouncement(title, message);
            
            Map<String, String> response = new HashMap<>();
            response.put("status", "success");
            response.put("message", "시스템 공지가 생성되었습니다.");
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            log.error("시스템 공지 생성 실패", e);
            Map<String, String> response = new HashMap<>();
            response.put("status", "error");
            response.put("message", "시스템 공지 생성에 실패했습니다.");
            return ResponseEntity.internalServerError().body(response);
        }
    }
    
    @PostMapping("/test-email")
    public ResponseEntity<Map<String, String>> sendTestEmail(@RequestBody Map<String, String> request) {
        try {
            String email = request.get("email");
            if (email == null || email.trim().isEmpty()) {
                Map<String, String> response = new HashMap<>();
                response.put("status", "error");
                response.put("message", "이메일 주소는 필수입니다.");
                return ResponseEntity.badRequest().body(response);
            }
            
            notificationService.createNotification(
                "test-user",
                "테스트 알림",
                "이메일 전송 기능 테스트입니다.",
                Notification.NotificationType.SYSTEM_ANNOUNCEMENT,
                email,
                null
            );
            
            Map<String, String> response = new HashMap<>();
            response.put("status", "success");
            response.put("message", "테스트 이메일이 발송되었습니다.");
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            log.error("테스트 이메일 발송 실패", e);
            Map<String, String> response = new HashMap<>();
            response.put("status", "error");
            response.put("message", "테스트 이메일 발송에 실패했습니다: " + e.getMessage());
            return ResponseEntity.internalServerError().body(response);
        }
    }
}