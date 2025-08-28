package com.example.kafka.config;

import com.example.kafka.entity.Poll;
import com.example.kafka.entity.PollOption;
import com.example.kafka.repository.PollRepository;
import com.example.kafka.repository.PollOptionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Arrays;

@Component
@RequiredArgsConstructor
@Slf4j
public class DataInitializer implements CommandLineRunner {
    
    private final PollRepository pollRepository;
    private final PollOptionRepository pollOptionRepository;
    
    @Override
    public void run(String... args) throws Exception {
        if (pollRepository.count() == 0) {
            log.info("초기 투표 데이터 생성 시작...");
            createSamplePolls();
            log.info("초기 투표 데이터 생성 완료!");
        }
    }
    
    private void createSamplePolls() {
        // 첫 번째 투표: 프로그래밍 언어
        Poll poll1 = new Poll();
        poll1.setTitle("가장 좋아하는 프로그래밍 언어는?");
        poll1.setDescription("개발자들이 가장 선호하는 프로그래밍 언어를 투표해주세요!");
        poll1.setCreatedAt(LocalDateTime.now());
        poll1.setActive(true);
        poll1 = pollRepository.save(poll1);
        
        createOptions(poll1, Arrays.asList("Java", "Python", "JavaScript", "Go"));
        
        // 두 번째 투표: 점심 메뉴
        Poll poll2 = new Poll();
        poll2.setTitle("오늘 점심 메뉴 추천");
        poll2.setDescription("점심으로 먹고 싶은 메뉴를 선택해주세요!");
        poll2.setCreatedAt(LocalDateTime.now());
        poll2.setActive(true);
        poll2 = pollRepository.save(poll2);
        
        createOptions(poll2, Arrays.asList("김치찌개", "불고기", "파스타", "피자"));
        
        // 세 번째 투표: 개발 환경
        Poll poll3 = new Poll();
        poll3.setTitle("선호하는 개발 환경은?");
        poll3.setDescription("개발할 때 주로 사용하는 환경을 알려주세요");
        poll3.setCreatedAt(LocalDateTime.now());
        poll3.setActive(true);
        poll3 = pollRepository.save(poll3);
        
        createOptions(poll3, Arrays.asList("IntelliJ IDEA", "Visual Studio Code", "Eclipse", "기타"));
    }
    
    private void createOptions(Poll poll, java.util.List<String> optionTexts) {
        for (String text : optionTexts) {
            PollOption option = new PollOption();
            option.setText(text);
            option.setPoll(poll);
            option.setVoteCount(0);
            pollOptionRepository.save(option);
        }
    }
}