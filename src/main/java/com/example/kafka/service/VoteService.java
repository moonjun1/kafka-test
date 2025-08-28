package com.example.kafka.service;

import com.example.kafka.dto.VoteEvent;
import com.example.kafka.entity.Poll;
import com.example.kafka.entity.PollOption;
import com.example.kafka.entity.VoteRecord;
import com.example.kafka.repository.PollRepository;
import com.example.kafka.repository.PollOptionRepository;
import com.example.kafka.repository.VoteRecordRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class VoteService {
    
    private final PollRepository pollRepository;
    private final PollOptionRepository pollOptionRepository;
    private final VoteRecordRepository voteRecordRepository;
    private final KafkaTemplate<String, VoteEvent> kafkaTemplate;
    private final RedisService redisService;
    private final NotificationService notificationService;
    
    private static final String VOTE_EVENTS_TOPIC = "vote-events";
    
    public List<Poll> getActivePolls() {
        return pollRepository.findByActiveTrue();
    }
    
    public Poll getPollById(Long pollId) {
        return pollRepository.findByIdWithOptions(pollId);
    }
    
    public Poll createPoll(String title, String description, List<String> options, LocalDateTime endsAt) {
        Poll poll = new Poll();
        poll.setTitle(title);
        poll.setDescription(description);
        poll.setCreatedAt(LocalDateTime.now());
        poll.setEndsAt(endsAt);
        poll.setActive(true);
        
        Poll savedPoll = pollRepository.save(poll);
        
        for (String optionText : options) {
            PollOption option = new PollOption();
            option.setText(optionText);
            option.setPoll(savedPoll);
            option.setVoteCount(0);
            pollOptionRepository.save(option);
        }
        
        Poll result = getPollById(savedPoll.getId());
        
        // 투표 생성 알림
        notificationService.notifyPollCreated(result, null);
        
        return result;
    }
    
    public Poll createPollWithImage(String title, String description, List<String> options, LocalDateTime endsAt, String imageUrl) {
        Poll poll = new Poll();
        poll.setTitle(title);
        poll.setDescription(description);
        poll.setCreatedAt(LocalDateTime.now());
        poll.setEndsAt(endsAt);
        poll.setActive(true);
        poll.setImageUrl(imageUrl);
        
        Poll savedPoll = pollRepository.save(poll);
        
        for (String optionText : options) {
            PollOption option = new PollOption();
            option.setText(optionText);
            option.setPoll(savedPoll);
            option.setVoteCount(0);
            pollOptionRepository.save(option);
        }
        
        Poll result = pollRepository.findByIdWithOptions(savedPoll.getId());
        
        // 투표 생성 알림
        notificationService.notifyPollCreated(result, null);
        
        return result;
    }
    
    // 기존 메서드 호환성을 위한 오버로드
    public Poll createPoll(String title, String description, List<String> options) {
        return createPoll(title, description, options, null);
    }
    
    // 고급 투표 생성 (새로운 기능들 포함)
    public Poll createAdvancedPoll(String title, String description, List<String> options, 
                                   LocalDateTime endsAt, String imageUrl, Poll.PollType pollType, 
                                   Integer maxSelections, Integer minSelections, 
                                   Boolean isAnonymous, Boolean resultsVisible, 
                                   Boolean showResultsAfterVote) {
        Poll poll = new Poll();
        poll.setTitle(title);
        poll.setDescription(description);
        poll.setCreatedAt(LocalDateTime.now());
        poll.setEndsAt(endsAt);
        poll.setActive(true);
        poll.setImageUrl(imageUrl);
        poll.setPollType(pollType);
        poll.setMaxSelections(maxSelections);
        poll.setMinSelections(minSelections);
        poll.setIsAnonymous(isAnonymous != null ? isAnonymous : false);
        poll.setResultsVisible(resultsVisible != null ? resultsVisible : true);
        poll.setShowResultsAfterVote(showResultsAfterVote != null ? showResultsAfterVote : true);
        
        // 다중 선택인 경우 기본값 설정
        if (pollType == Poll.PollType.MULTIPLE_CHOICE) {
            if (maxSelections == null) poll.setMaxSelections(options.size());
            if (minSelections == null) poll.setMinSelections(1);
        }
        
        Poll savedPoll = pollRepository.save(poll);
        
        for (String optionText : options) {
            PollOption option = new PollOption();
            option.setText(optionText);
            option.setPoll(savedPoll);
            option.setVoteCount(0);
            pollOptionRepository.save(option);
        }
        
        Poll result = pollRepository.findByIdWithOptions(savedPoll.getId());
        
        // 투표 생성 알림
        notificationService.notifyPollCreated(result, null);
        
        return result;
    }
    
    public boolean isPollExpired(Long pollId) {
        Poll poll = pollRepository.findById(pollId).orElse(null);
        if (poll == null || poll.getEndsAt() == null) {
            return false;
        }
        return poll.getEndsAt().isBefore(LocalDateTime.now());
    }
    
    public long getTimeUntilExpiry(Long pollId) {
        Poll poll = pollRepository.findById(pollId).orElse(null);
        if (poll == null || poll.getEndsAt() == null) {
            return -1;
        }
        
        LocalDateTime now = LocalDateTime.now();
        if (poll.getEndsAt().isBefore(now)) {
            return 0;
        }
        
        return java.time.Duration.between(now, poll.getEndsAt()).getSeconds();
    }
    
    @Transactional
    public void castVote(Long pollId, Long optionId, String userId) throws IllegalStateException {
        log.info("투표 처리: pollId={}, optionId={}, userId={}", pollId, optionId, userId);
        
        // 중복 투표 확인
        if (redisService.hasUserVotedForPoll(userId, pollId)) {
            Long previousOption = redisService.getUserVoteForPoll(userId, pollId);
            log.warn("중복 투표 시도: userId={}, pollId={}, previousOption={}", userId, pollId, previousOption);
            throw new IllegalStateException("이미 이 투표에 참여하셨습니다.");
        }
        
        // 투표 유효성 검증
        Poll poll = pollRepository.findById(pollId).orElse(null);
        if (poll == null || !poll.getActive()) {
            throw new IllegalStateException("존재하지 않거나 비활성화된 투표입니다.");
        }
        
        // Redis에 투표 기록
        redisService.recordUserVote(userId, pollId, optionId);
        
        // Kafka 이벤트 발행
        VoteEvent voteEvent = new VoteEvent();
        voteEvent.setEventType("VOTE_CAST");
        voteEvent.setPollId(pollId);
        voteEvent.setOptionId(optionId);
        voteEvent.setUserId(userId);
        voteEvent.setTimestamp(LocalDateTime.now());
        voteEvent.setSessionId(UUID.randomUUID().toString());
        
        kafkaTemplate.send(VOTE_EVENTS_TOPIC, voteEvent);
        log.info("Kafka 이벤트 발행 완료: {}", voteEvent);
    }
    
    public boolean hasUserVoted(String userId, Long pollId) {
        return redisService.hasUserVotedForPoll(userId, pollId);
    }
    
    public Long getUserVote(String userId, Long pollId) {
        return redisService.getUserVoteForPoll(userId, pollId);
    }
    
    public long getActiveUserCount(Long pollId) {
        return redisService.getActiveUserCount(pollId);
    }
    
    // 다중 선택 투표
    @Transactional
    public void castMultipleVotes(Long pollId, List<Long> optionIds, String userId, String userNickname, String userIp) 
            throws IllegalStateException {
        log.info("다중 선택 투표 처리: pollId={}, optionIds={}, userId={}", pollId, optionIds, userId);
        
        Poll poll = pollRepository.findById(pollId).orElse(null);
        if (poll == null || !poll.getActive()) {
            throw new IllegalStateException("존재하지 않거나 비활성화된 투표입니다.");
        }
        
        if (poll.getPollType() != Poll.PollType.MULTIPLE_CHOICE) {
            throw new IllegalStateException("다중 선택 투표가 아닙니다.");
        }
        
        // 기존 투표 확인
        List<VoteRecord> existingVotes = voteRecordRepository.findByPollIdAndUserId(pollId, userId);
        if (!existingVotes.isEmpty()) {
            throw new IllegalStateException("이미 이 투표에 참여하셨습니다.");
        }
        
        // 선택 개수 검증
        if (optionIds.size() < poll.getMinSelections()) {
            throw new IllegalStateException("최소 " + poll.getMinSelections() + "개 이상 선택해야 합니다.");
        }
        
        if (optionIds.size() > poll.getMaxSelections()) {
            throw new IllegalStateException("최대 " + poll.getMaxSelections() + "개까지 선택 가능합니다.");
        }
        
        // 투표 기록 저장
        for (Long optionId : optionIds) {
            PollOption option = pollOptionRepository.findById(optionId).orElse(null);
            if (option == null || !option.getPoll().getId().equals(pollId)) {
                throw new IllegalStateException("유효하지 않은 선택지입니다.");
            }
            
            // VoteRecord 생성
            VoteRecord voteRecord = new VoteRecord();
            voteRecord.setPoll(poll);
            voteRecord.setPollOption(option);
            voteRecord.setUserId(userId);
            voteRecord.setUserNickname(poll.getIsAnonymous() ? null : userNickname);
            voteRecord.setUserIp(userIp);
            voteRecordRepository.save(voteRecord);
            
            // 기존 카운트 증가
            option.setVoteCount(option.getVoteCount() + 1);
            pollOptionRepository.save(option);
        }
        
        // Redis에 투표 기록
        redisService.recordUserVote(userId, pollId, optionIds.get(0)); // 첫 번째 선택지만 저장 (중복 방지용)
        
        // Kafka 이벤트 발행
        for (Long optionId : optionIds) {
            VoteEvent voteEvent = new VoteEvent();
            voteEvent.setEventType("VOTE_CAST");
            voteEvent.setPollId(pollId);
            voteEvent.setOptionId(optionId);
            voteEvent.setUserId(userId);
            voteEvent.setTimestamp(LocalDateTime.now());
            
            kafkaTemplate.send(VOTE_EVENTS_TOPIC, voteEvent);
        }
        
        log.info("다중 선택 투표 완료: pollId={}, userId={}, selections={}", pollId, userId, optionIds.size());
    }
    
    // 가중치 투표
    @Transactional
    public void castWeightedVote(Long pollId, Long optionId, String userId, String userNickname, 
                                 String userIp, Integer rating) throws IllegalStateException {
        log.info("가중치 투표 처리: pollId={}, optionId={}, userId={}, rating={}", pollId, optionId, userId, rating);
        
        Poll poll = pollRepository.findById(pollId).orElse(null);
        if (poll == null || !poll.getActive()) {
            throw new IllegalStateException("존재하지 않거나 비활성화된 투표입니다.");
        }
        
        if (poll.getPollType() != Poll.PollType.WEIGHTED_RATING) {
            throw new IllegalStateException("가중치 평가 투표가 아닙니다.");
        }
        
        // 평점 범위 검증
        if (rating < 1 || rating > 5) {
            throw new IllegalStateException("평점은 1-5점 사이여야 합니다.");
        }
        
        // 기존 투표 확인
        List<VoteRecord> existingVotes = voteRecordRepository.findByPollIdAndUserId(pollId, userId);
        if (!existingVotes.isEmpty()) {
            throw new IllegalStateException("이미 이 투표에 참여하셨습니다.");
        }
        
        PollOption option = pollOptionRepository.findById(optionId).orElse(null);
        if (option == null || !option.getPoll().getId().equals(pollId)) {
            throw new IllegalStateException("유효하지 않은 선택지입니다.");
        }
        
        // VoteRecord 생성
        VoteRecord voteRecord = new VoteRecord();
        voteRecord.setPoll(poll);
        voteRecord.setPollOption(option);
        voteRecord.setUserId(userId);
        voteRecord.setUserNickname(poll.getIsAnonymous() ? null : userNickname);
        voteRecord.setUserIp(userIp);
        voteRecord.setWeightValue(rating);
        voteRecordRepository.save(voteRecord);
        
        // 기존 카운트 증가 (가중치는 별도 계산)
        option.setVoteCount(option.getVoteCount() + 1);
        pollOptionRepository.save(option);
        
        // Redis에 투표 기록
        redisService.recordUserVote(userId, pollId, optionId);
        
        // Kafka 이벤트 발행
        VoteEvent voteEvent = new VoteEvent();
        voteEvent.setEventType("WEIGHTED_VOTE_CAST");
        voteEvent.setPollId(pollId);
        voteEvent.setOptionId(optionId);
        voteEvent.setUserId(userId);
        voteEvent.setTimestamp(LocalDateTime.now());
        
        kafkaTemplate.send(VOTE_EVENTS_TOPIC, voteEvent);
        
        log.info("가중치 투표 완료: pollId={}, userId={}, rating={}", pollId, userId, rating);
    }
    
    // 투표 결과 조회 (권한 체크 포함)
    public Poll getPollWithResults(Long pollId, String userId) {
        Poll poll = pollRepository.findByIdWithOptions(pollId);
        if (poll == null) {
            return null;
        }
        
        // 결과 공개 설정 확인
        if (!poll.getResultsVisible()) {
            // 결과가 비공개인 경우, 투표한 사용자만 결과 확인 가능
            List<VoteRecord> userVotes = voteRecordRepository.findByPollIdAndUserId(pollId, userId);
            if (userVotes.isEmpty() && !poll.getShowResultsAfterVote()) {
                // 투표 안 했고, 투표 후 결과 보기도 비활성화된 경우
                poll.getOptions().forEach(option -> option.setVoteCount(0));
            }
        }
        
        return poll;
    }
    
    // 사용자 투표 이력 조회
    public List<VoteRecord> getUserVoteHistory(String userId, Long pollId) {
        return voteRecordRepository.findByPollIdAndUserId(pollId, userId);
    }
    
    // 투표 통계 조회
    public Object[] getVoteStatistics(Long pollId) {
        List<Object[]> summaryList = voteRecordRepository.findParticipationSummary(pollId);
        return summaryList.isEmpty() ? new Object[]{0L, 0L} : summaryList.get(0);
    }
}