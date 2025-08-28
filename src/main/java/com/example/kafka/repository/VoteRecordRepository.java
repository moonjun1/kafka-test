package com.example.kafka.repository;

import com.example.kafka.entity.VoteRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface VoteRecordRepository extends JpaRepository<VoteRecord, Long> {
    
    // 사용자별 투표 기록 조회
    List<VoteRecord> findByPollIdAndUserId(Long pollId, String userId);
    
    // 특정 투표의 모든 기록 조회
    List<VoteRecord> findByPollIdOrderByCreatedAtDesc(Long pollId);
    
    // 시간대별 투표 참여 통계
    @Query("SELECT HOUR(v.createdAt) as hour, COUNT(v) as count " +
           "FROM VoteRecord v WHERE v.poll.id = :pollId " +
           "GROUP BY HOUR(v.createdAt) ORDER BY hour")
    List<Object[]> findHourlyParticipationStats(@Param("pollId") Long pollId);
    
    // 일별 투표 참여 통계
    @Query("SELECT DATE(v.createdAt) as date, COUNT(DISTINCT v.userId) as uniqueUsers, COUNT(v) as totalVotes " +
           "FROM VoteRecord v WHERE v.poll.id = :pollId " +
           "GROUP BY DATE(v.createdAt) ORDER BY date")
    List<Object[]> findDailyParticipationStats(@Param("pollId") Long pollId);
    
    // 특정 기간 투표 기록 조회
    @Query("SELECT v FROM VoteRecord v WHERE v.poll.id = :pollId " +
           "AND v.createdAt BETWEEN :startDate AND :endDate " +
           "ORDER BY v.createdAt DESC")
    List<VoteRecord> findByPollIdAndDateRange(@Param("pollId") Long pollId,
                                              @Param("startDate") LocalDateTime startDate,
                                              @Param("endDate") LocalDateTime endDate);
    
    // 가중치 투표 평균 점수 계산
    @Query("SELECT v.pollOption.id, AVG(CAST(v.weightValue AS double)) as avgScore, COUNT(v) as voteCount " +
           "FROM VoteRecord v WHERE v.poll.id = :pollId AND v.weightValue IS NOT NULL " +
           "GROUP BY v.pollOption.id")
    List<Object[]> findWeightedAveragesByPollId(@Param("pollId") Long pollId);
    
    // 사용자 참여 패턴 분석
    @Query("SELECT v.userId, COUNT(v) as voteCount, MIN(v.createdAt) as firstVote, MAX(v.createdAt) as lastVote " +
           "FROM VoteRecord v WHERE v.poll.id = :pollId " +
           "GROUP BY v.userId ORDER BY voteCount DESC")
    List<Object[]> findUserParticipationPatterns(@Param("pollId") Long pollId);
    
    // 전체 투표 참여율 통계
    @Query("SELECT COUNT(DISTINCT v.userId), COUNT(v) " +
           "FROM VoteRecord v WHERE v.poll.id = :pollId")
    List<Object[]> findParticipationSummary(@Param("pollId") Long pollId);
    
    // 특정 옵션에 대한 투표 기록
    List<VoteRecord> findByPollOptionIdOrderByCreatedAtDesc(Long optionId);
    
    // 익명 투표가 아닌 경우 사용자 정보와 함께 조회
    @Query("SELECT v FROM VoteRecord v WHERE v.poll.id = :pollId AND v.poll.isAnonymous = false " +
           "ORDER BY v.createdAt DESC")
    List<VoteRecord> findNonAnonymousVotesByPollId(@Param("pollId") Long pollId);
}