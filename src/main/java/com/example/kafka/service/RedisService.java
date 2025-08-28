package com.example.kafka.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class RedisService {
    
    private final RedisTemplate<String, Object> redisTemplate;
    
    private static final String VOTE_KEY_PREFIX = "vote:";
    private static final String USER_VOTES_PREFIX = "user_votes:";
    private static final String POLL_RESULTS_PREFIX = "poll_results:";
    private static final String ACTIVE_USERS_PREFIX = "active_users:";
    
    // 중복 투표 확인
    public boolean hasUserVotedForPoll(String userId, Long pollId) {
        String key = VOTE_KEY_PREFIX + pollId + ":users";
        return redisTemplate.opsForSet().isMember(key, userId);
    }
    
    // 사용자 투표 기록
    public void recordUserVote(String userId, Long pollId, Long optionId) {
        String voteKey = VOTE_KEY_PREFIX + pollId + ":users";
        String userVoteKey = USER_VOTES_PREFIX + userId;
        
        // 투표한 사용자 집합에 추가
        redisTemplate.opsForSet().add(voteKey, userId);
        
        // 사용자의 투표 기록에 추가
        redisTemplate.opsForHash().put(userVoteKey, pollId.toString(), optionId.toString());
        
        // 24시간 TTL 설정
        redisTemplate.expire(voteKey, Duration.ofHours(24));
        redisTemplate.expire(userVoteKey, Duration.ofHours(24));
        
        log.info("사용자 투표 기록 완료: userId={}, pollId={}, optionId={}", userId, pollId, optionId);
    }
    
    // 사용자가 투표한 선택지 조회
    public Long getUserVoteForPoll(String userId, Long pollId) {
        String userVoteKey = USER_VOTES_PREFIX + userId;
        Object optionId = redisTemplate.opsForHash().get(userVoteKey, pollId.toString());
        return optionId != null ? Long.valueOf(optionId.toString()) : null;
    }
    
    // 투표 결과 캐싱
    public void cachePollResults(Long pollId, Object pollData) {
        String key = POLL_RESULTS_PREFIX + pollId;
        redisTemplate.opsForValue().set(key, pollData, Duration.ofMinutes(5));
        log.info("투표 결과 캐시 저장: pollId={}", pollId);
    }
    
    // 캐시된 투표 결과 조회
    public Object getCachedPollResults(Long pollId) {
        String key = POLL_RESULTS_PREFIX + pollId;
        return redisTemplate.opsForValue().get(key);
    }
    
    // 활성 사용자 관리
    public void addActiveUser(String userId, Long pollId) {
        String key = ACTIVE_USERS_PREFIX + pollId;
        redisTemplate.opsForSet().add(key, userId);
        redisTemplate.expire(key, Duration.ofMinutes(30));
    }
    
    public void removeActiveUser(String userId, Long pollId) {
        String key = ACTIVE_USERS_PREFIX + pollId;
        redisTemplate.opsForSet().remove(key, userId);
    }
    
    public long getActiveUserCount(Long pollId) {
        String key = ACTIVE_USERS_PREFIX + pollId;
        Set<Object> activeUsers = redisTemplate.opsForSet().members(key);
        return activeUsers != null ? activeUsers.size() : 0;
    }
    
    public Set<Object> getActiveUsers(Long pollId) {
        String key = ACTIVE_USERS_PREFIX + pollId;
        return redisTemplate.opsForSet().members(key);
    }
    
    // 투표 통계 캐싱
    public void incrementVoteCount(Long pollId, Long optionId) {
        String key = POLL_RESULTS_PREFIX + pollId + ":option:" + optionId;
        redisTemplate.opsForValue().increment(key);
        redisTemplate.expire(key, Duration.ofHours(1));
    }
    
    public Long getCachedVoteCount(Long pollId, Long optionId) {
        String key = POLL_RESULTS_PREFIX + pollId + ":option:" + optionId;
        Object count = redisTemplate.opsForValue().get(key);
        return count != null ? Long.valueOf(count.toString()) : 0L;
    }
    
    // 세션 관리
    public void setUserSession(String sessionId, String userId, String username) {
        String key = "session:" + sessionId;
        redisTemplate.opsForHash().put(key, "userId", userId);
        redisTemplate.opsForHash().put(key, "username", username);
        redisTemplate.expire(key, Duration.ofHours(2));
    }
    
    public String getUserFromSession(String sessionId) {
        String key = "session:" + sessionId;
        Object userId = redisTemplate.opsForHash().get(key, "userId");
        return userId != null ? userId.toString() : null;
    }
}