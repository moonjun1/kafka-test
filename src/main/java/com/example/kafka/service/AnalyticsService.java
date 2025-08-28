package com.example.kafka.service;

import com.example.kafka.entity.VoteRecord;
import com.example.kafka.repository.VoteRecordRepository;
import com.example.kafka.repository.PollRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class AnalyticsService {
    
    private final VoteRecordRepository voteRecordRepository;
    private final PollRepository pollRepository;
    
    // 투표 참여율 분석
    public Map<String, Object> getParticipationAnalysis(Long pollId) {
        log.info("투표 참여율 분석 시작: pollId={}", pollId);
        
        Map<String, Object> analysis = new HashMap<>();
        
        // 기본 통계
        List<Object[]> summaryList = voteRecordRepository.findParticipationSummary(pollId);
        Long uniqueParticipants = 0L;
        Long totalVotes = 0L;
        
        if (!summaryList.isEmpty() && summaryList.get(0) != null) {
            Object[] summary = summaryList.get(0);
            uniqueParticipants = summary[0] != null ? ((Number) summary[0]).longValue() : 0L;
            totalVotes = summary[1] != null ? ((Number) summary[1]).longValue() : 0L;
        }
        
        analysis.put("uniqueParticipants", uniqueParticipants);
        analysis.put("totalVotes", totalVotes);
        analysis.put("averageVotesPerUser", totalVotes.doubleValue() / Math.max(uniqueParticipants, 1));
        
        // 시간대별 참여 패턴
        List<Object[]> hourlyStats = voteRecordRepository.findHourlyParticipationStats(pollId);
        Map<String, Object> hourlyData = new HashMap<>();
        hourlyData.put("labels", hourlyStats.stream().map(arr -> arr[0] + "시").collect(Collectors.toList()));
        hourlyData.put("data", hourlyStats.stream().map(arr -> arr[1]).collect(Collectors.toList()));
        analysis.put("hourlyParticipation", hourlyData);
        
        // 일별 참여 통계
        List<Object[]> dailyStats = voteRecordRepository.findDailyParticipationStats(pollId);
        Map<String, Object> dailyData = new HashMap<>();
        dailyData.put("labels", dailyStats.stream()
            .map(arr -> ((java.sql.Date) arr[0]).toLocalDate().format(DateTimeFormatter.ofPattern("MM/dd")))
            .collect(Collectors.toList()));
        dailyData.put("uniqueUsers", dailyStats.stream().map(arr -> arr[1]).collect(Collectors.toList()));
        dailyData.put("totalVotes", dailyStats.stream().map(arr -> arr[2]).collect(Collectors.toList()));
        analysis.put("dailyParticipation", dailyData);
        
        log.info("투표 참여율 분석 완료: pollId={}, participants={}", pollId, uniqueParticipants);
        return analysis;
    }
    
    // 사용자 행동 분석
    public Map<String, Object> getUserBehaviorAnalysis(Long pollId) {
        log.info("사용자 행동 분석 시작: pollId={}", pollId);
        
        Map<String, Object> analysis = new HashMap<>();
        
        // 사용자 참여 패턴
        List<Object[]> userPatterns = voteRecordRepository.findUserParticipationPatterns(pollId);
        
        // 참여도별 사용자 분포
        Map<String, Long> participationDistribution = new HashMap<>();
        participationDistribution.put("단일 참여", 0L);
        participationDistribution.put("다중 참여", 0L);
        
        List<Map<String, Object>> topParticipants = new ArrayList<>();
        
        for (Object[] pattern : userPatterns) {
            String userId = (String) pattern[0];
            Long voteCount = (Long) pattern[1];
            LocalDateTime firstVote = (LocalDateTime) pattern[2];
            LocalDateTime lastVote = (LocalDateTime) pattern[3];
            
            if (voteCount == 1) {
                participationDistribution.put("단일 참여", participationDistribution.get("단일 참여") + 1);
            } else {
                participationDistribution.put("다중 참여", participationDistribution.get("다중 참여") + 1);
            }
            
            // 상위 참여자 (익명이 아닌 경우만)
            if (topParticipants.size() < 10) {
                Map<String, Object> participant = new HashMap<>();
                participant.put("userId", userId.substring(0, Math.min(6, userId.length())) + "***");
                participant.put("voteCount", voteCount);
                participant.put("participationPeriod", 
                    java.time.Duration.between(firstVote, lastVote).toMinutes() + "분");
                topParticipants.add(participant);
            }
        }
        
        analysis.put("participationDistribution", participationDistribution);
        analysis.put("topParticipants", topParticipants);
        
        // 참여 시간 분석
        List<VoteRecord> allVotes = voteRecordRepository.findByPollIdOrderByCreatedAtDesc(pollId);
        if (!allVotes.isEmpty()) {
            LocalDateTime firstVote = allVotes.get(allVotes.size() - 1).getCreatedAt();
            LocalDateTime lastVote = allVotes.get(0).getCreatedAt();
            
            analysis.put("votingPeriod", java.time.Duration.between(firstVote, lastVote).toHours() + "시간");
            analysis.put("firstVoteTime", firstVote.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")));
            analysis.put("lastVoteTime", lastVote.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")));
        }
        
        log.info("사용자 행동 분석 완료: pollId={}", pollId);
        return analysis;
    }
    
    // 투표 결과 트렌드 분석
    public Map<String, Object> getVoteTrendAnalysis(Long pollId) {
        log.info("투표 트렌드 분석 시작: pollId={}", pollId);
        
        Map<String, Object> analysis = new HashMap<>();
        
        List<VoteRecord> votes = voteRecordRepository.findByPollIdOrderByCreatedAtDesc(pollId);
        
        // 시간별 투표 누적 추이
        Map<String, List<Integer>> cumulativeTrends = new HashMap<>();
        Map<String, Integer> optionCounts = new HashMap<>();
        List<String> timeLabels = new ArrayList<>();
        
        // 옵션별 초기화
        votes.stream()
            .map(vote -> vote.getPollOption().getText())
            .distinct()
            .forEach(optionText -> {
                cumulativeTrends.put(optionText, new ArrayList<>());
                optionCounts.put(optionText, 0);
            });
        
        // 시간순으로 정렬하여 누적 계산
        votes.stream()
            .sorted(Comparator.comparing(VoteRecord::getCreatedAt))
            .forEach(vote -> {
                String optionText = vote.getPollOption().getText();
                String timeLabel = vote.getCreatedAt().format(DateTimeFormatter.ofPattern("HH:mm"));
                
                // 해당 옵션 카운트 증가
                optionCounts.put(optionText, optionCounts.get(optionText) + 1);
                
                // 모든 옵션의 현재 누적값 저장
                cumulativeTrends.forEach((option, trends) -> 
                    trends.add(optionCounts.get(option)));
                
                if (!timeLabels.contains(timeLabel)) {
                    timeLabels.add(timeLabel);
                }
            });
        
        analysis.put("timeLabels", timeLabels);
        analysis.put("cumulativeTrends", cumulativeTrends);
        
        // 투표 속도 분석 (분당 투표 수)
        if (votes.size() > 1) {
            LocalDateTime startTime = votes.get(votes.size() - 1).getCreatedAt();
            LocalDateTime endTime = votes.get(0).getCreatedAt();
            long durationMinutes = java.time.Duration.between(startTime, endTime).toMinutes();
            
            double votesPerMinute = durationMinutes > 0 ? (double) votes.size() / durationMinutes : 0;
            analysis.put("averageVotesPerMinute", Math.round(votesPerMinute * 100.0) / 100.0);
        }
        
        // 가중치 투표인 경우 평균 점수 분석
        List<Object[]> weightedAverages = voteRecordRepository.findWeightedAveragesByPollId(pollId);
        if (!weightedAverages.isEmpty()) {
            Map<String, Object> ratingAnalysis = new HashMap<>();
            
            for (Object[] weighted : weightedAverages) {
                Long optionId = (Long) weighted[0];
                Double avgScore = (Double) weighted[1];
                Long voteCount = (Long) weighted[2];
                
                // 옵션 텍스트 찾기
                votes.stream()
                    .filter(vote -> vote.getPollOption().getId().equals(optionId))
                    .findFirst()
                    .ifPresent(vote -> {
                        String optionText = vote.getPollOption().getText();
                        Map<String, Object> optionRating = new HashMap<>();
                        optionRating.put("averageScore", Math.round(avgScore * 100.0) / 100.0);
                        optionRating.put("voteCount", voteCount);
                        ratingAnalysis.put(optionText, optionRating);
                    });
            }
            analysis.put("weightedRatings", ratingAnalysis);
        }
        
        log.info("투표 트렌드 분석 완료: pollId={}", pollId);
        return analysis;
    }
    
    // 전체 시스템 통계
    public Map<String, Object> getSystemStatistics() {
        log.info("시스템 전체 통계 조회 시작");
        
        Map<String, Object> stats = new HashMap<>();
        
        // 전체 투표 수
        long totalPolls = pollRepository.count();
        long activePolls = pollRepository.countByActiveTrue();
        
        // 전체 투표 참여 수
        long totalVotes = voteRecordRepository.count();
        
        // 고유 참여자 수 (대략적)
        long uniqueParticipants = voteRecordRepository.findAll().stream()
            .map(VoteRecord::getUserId)
            .collect(Collectors.toSet())
            .size();
        
        stats.put("totalPolls", totalPolls);
        stats.put("activePolls", activePolls);
        stats.put("totalVotes", totalVotes);
        stats.put("uniqueParticipants", uniqueParticipants);
        
        if (totalPolls > 0) {
            stats.put("averageVotesPerPoll", Math.round(((double) totalVotes / totalPolls) * 100.0) / 100.0);
        }
        
        log.info("시스템 전체 통계 조회 완료: polls={}, votes={}", totalPolls, totalVotes);
        return stats;
    }
    
    // 특정 기간 통계
    public Map<String, Object> getPeriodStatistics(LocalDateTime startDate, LocalDateTime endDate) {
        log.info("기간별 통계 조회: {} ~ {}", startDate, endDate);
        
        Map<String, Object> stats = new HashMap<>();
        
        // 해당 기간 투표들 조회
        List<VoteRecord> periodVotes = voteRecordRepository.findAll().stream()
            .filter(vote -> vote.getCreatedAt().isAfter(startDate) && vote.getCreatedAt().isBefore(endDate))
            .collect(Collectors.toList());
        
        stats.put("totalVotes", periodVotes.size());
        stats.put("uniqueParticipants", 
            periodVotes.stream().map(VoteRecord::getUserId).collect(Collectors.toSet()).size());
        
        // 일별 투표 수
        Map<String, Long> dailyVotes = periodVotes.stream()
            .collect(Collectors.groupingBy(
                vote -> vote.getCreatedAt().toLocalDate().toString(),
                Collectors.counting()
            ));
        
        stats.put("dailyBreakdown", dailyVotes);
        
        log.info("기간별 통계 조회 완료: votes={}", periodVotes.size());
        return stats;
    }
}