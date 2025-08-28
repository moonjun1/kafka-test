package com.example.kafka.service;

import com.example.kafka.entity.User;
import com.example.kafka.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Random;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserService {
    
    private final UserRepository userRepository;
    private final RedisService redisService;
    
    // 기본 아바타 이모지들
    private static final List<String> DEFAULT_AVATARS = Arrays.asList(
        "😀", "😃", "😄", "😁", "😆", "😅", "😂", "🤣", "😊", "😇",
        "🙂", "🙃", "😉", "😌", "😍", "🥰", "😘", "😗", "😙", "😚",
        "😋", "😛", "😝", "😜", "🤪", "🤨", "🧐", "🤓", "😎", "🤩",
        "🥳", "😏", "😒", "😞", "😔", "😟", "😕", "🙁", "☹️", "😣",
        "🐶", "🐱", "🐭", "🐹", "🐰", "🦊", "🐻", "🐼", "🐨", "🐯",
        "🦁", "🐮", "🐷", "🐸", "🐵", "🙈", "🙉", "🙊", "🐒", "🐔"
    );
    
    // 기본 닉네임 접두사들
    private static final List<String> NICKNAME_PREFIXES = Arrays.asList(
        "행복한", "즐거운", "신나는", "멋진", "귀여운", "똑똑한", "재미있는", "활발한",
        "조용한", "차분한", "친절한", "상냥한", "웃음", "기쁨", "희망", "꿈꾸는"
    );
    
    private static final List<String> NICKNAME_SUFFIXES = Arrays.asList(
        "사자", "호랑이", "곰", "토끼", "다람쥐", "고양이", "강아지", "팬더",
        "코알라", "여우", "늑대", "독수리", "나비", "꽃", "별", "달"
    );
    
    @Transactional
    public User createOrUpdateUser(String userId, String nickname) {
        Optional<User> existingUser = userRepository.findById(userId);
        
        if (existingUser.isPresent()) {
            User user = existingUser.get();
            if (nickname != null && !nickname.trim().isEmpty()) {
                user.setNickname(nickname.trim());
            }
            user.setLastActive(LocalDateTime.now());
            return userRepository.save(user);
        } else {
            // 새 사용자 생성
            User newUser = new User();
            newUser.setId(userId);
            newUser.setNickname(nickname != null ? nickname.trim() : generateRandomNickname());
            newUser.setAvatarUrl(getRandomDefaultAvatar());
            newUser.setAvatarType(User.AvatarType.DEFAULT);
            newUser.setCreatedAt(LocalDateTime.now());
            newUser.setLastActive(LocalDateTime.now());
            newUser.setActive(true);
            
            return userRepository.save(newUser);
        }
    }
    
    public Optional<User> getUser(String userId) {
        return userRepository.findById(userId);
    }
    
    public boolean isNicknameAvailable(String nickname, String excludeUserId) {
        if (nickname == null || nickname.trim().isEmpty()) {
            return false;
        }
        
        Optional<User> existingUser = userRepository.findByNickname(nickname.trim());
        return existingUser.isEmpty() || existingUser.get().getId().equals(excludeUserId);
    }
    
    @Transactional
    public User updateNickname(String userId, String newNickname) {
        if (!isNicknameAvailable(newNickname, userId)) {
            throw new IllegalArgumentException("이미 사용 중인 닉네임입니다.");
        }
        
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new IllegalArgumentException("사용자를 찾을 수 없습니다."));
        
        user.setNickname(newNickname.trim());
        return userRepository.save(user);
    }
    
    @Transactional
    public User updateAvatar(String userId, String avatarUrl, User.AvatarType avatarType) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new IllegalArgumentException("사용자를 찾을 수 없습니다."));
        
        user.setAvatarUrl(avatarUrl);
        user.setAvatarType(avatarType);
        return userRepository.save(user);
    }
    
    public List<String> getAvailableDefaultAvatars() {
        return DEFAULT_AVATARS;
    }
    
    private String generateRandomNickname() {
        Random random = new Random();
        String prefix = NICKNAME_PREFIXES.get(random.nextInt(NICKNAME_PREFIXES.size()));
        String suffix = NICKNAME_SUFFIXES.get(random.nextInt(NICKNAME_SUFFIXES.size()));
        String baseNickname = prefix + suffix;
        
        // 중복 확인 후 숫자 추가
        String nickname = baseNickname;
        int counter = 1;
        while (userRepository.existsByNickname(nickname)) {
            nickname = baseNickname + counter;
            counter++;
        }
        
        return nickname;
    }
    
    private String getRandomDefaultAvatar() {
        Random random = new Random();
        return DEFAULT_AVATARS.get(random.nextInt(DEFAULT_AVATARS.size()));
    }
    
    @Transactional
    public void updateUserActivity(String userId) {
        userRepository.findById(userId).ifPresent(user -> {
            user.setLastActive(LocalDateTime.now());
            userRepository.save(user);
        });
    }
    
    public long getActiveUserCount() {
        LocalDateTime oneHourAgo = LocalDateTime.now().minusHours(1);
        return userRepository.countActiveUsersSince(oneHourAgo);
    }
}