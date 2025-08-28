package com.example.kafka.controller;

import com.example.kafka.entity.User;
import com.example.kafka.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
@Slf4j
@CrossOrigin(origins = "*")
public class UserController {
    
    private final UserService userService;
    
    @PostMapping("/register")
    public ResponseEntity<User> registerOrUpdateUser(@RequestBody Map<String, String> request) {
        String userId = request.get("userId");
        String nickname = request.get("nickname");
        
        if (userId == null || userId.trim().isEmpty()) {
            return ResponseEntity.badRequest().build();
        }
        
        try {
            User user = userService.createOrUpdateUser(userId, nickname);
            log.info("사용자 등록/업데이트: userId={}, nickname={}", userId, user.getNickname());
            return ResponseEntity.ok(user);
        } catch (Exception e) {
            log.error("사용자 등록 실패", e);
            return ResponseEntity.internalServerError().build();
        }
    }
    
    @GetMapping("/{userId}")
    public ResponseEntity<User> getUser(@PathVariable String userId) {
        Optional<User> user = userService.getUser(userId);
        return user.map(ResponseEntity::ok)
                  .orElse(ResponseEntity.notFound().build());
    }
    
    @PostMapping("/{userId}/nickname")
    public ResponseEntity<Map<String, Object>> updateNickname(
            @PathVariable String userId,
            @RequestBody Map<String, String> request) {
        
        String newNickname = request.get("nickname");
        
        if (newNickname == null || newNickname.trim().isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "message", "닉네임을 입력해주세요."
            ));
        }
        
        if (newNickname.trim().length() > 20) {
            return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "message", "닉네임은 20자 이하로 입력해주세요."
            ));
        }
        
        try {
            User updatedUser = userService.updateNickname(userId, newNickname);
            return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "닉네임이 변경되었습니다.",
                "user", updatedUser
            ));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "message", e.getMessage()
            ));
        } catch (Exception e) {
            log.error("닉네임 변경 실패", e);
            return ResponseEntity.internalServerError().body(Map.of(
                "success", false,
                "message", "닉네임 변경에 실패했습니다."
            ));
        }
    }
    
    @PostMapping("/{userId}/avatar")
    public ResponseEntity<Map<String, Object>> updateAvatar(
            @PathVariable String userId,
            @RequestBody Map<String, String> request) {
        
        String avatarUrl = request.get("avatarUrl");
        String avatarTypeStr = request.getOrDefault("avatarType", "DEFAULT");
        
        if (avatarUrl == null || avatarUrl.trim().isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "message", "아바타를 선택해주세요."
            ));
        }
        
        try {
            User.AvatarType avatarType = User.AvatarType.valueOf(avatarTypeStr.toUpperCase());
            User updatedUser = userService.updateAvatar(userId, avatarUrl, avatarType);
            
            return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "아바타가 변경되었습니다.",
                "user", updatedUser
            ));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "message", "잘못된 요청입니다."
            ));
        } catch (Exception e) {
            log.error("아바타 변경 실패", e);
            return ResponseEntity.internalServerError().body(Map.of(
                "success", false,
                "message", "아바타 변경에 실패했습니다."
            ));
        }
    }
    
    @GetMapping("/nickname/check")
    public ResponseEntity<Map<String, Object>> checkNicknameAvailability(
            @RequestParam String nickname,
            @RequestParam(required = false) String excludeUserId) {
        
        boolean available = userService.isNicknameAvailable(nickname, excludeUserId);
        
        return ResponseEntity.ok(Map.of(
            "available", available,
            "message", available ? "사용 가능한 닉네임입니다." : "이미 사용 중인 닉네임입니다."
        ));
    }
    
    @GetMapping("/avatars/default")
    public ResponseEntity<List<String>> getDefaultAvatars() {
        return ResponseEntity.ok(userService.getAvailableDefaultAvatars());
    }
}