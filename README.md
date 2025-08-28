# Kafka 실시간 투표 시스템

Spring Boot와 Apache Kafka를 활용한 실시간 투표 및 채팅 시스템
<img width="1115" height="871" alt="스크린샷 2025-08-28 223706 - 복사본" src="https://github.com/user-attachments/assets/7c1e9a79-ea8d-423e-a6cb-5339191f10d2" />
<img width="1068" height="873" alt="스크린샷 2025-08-28 223647 - 복사본" src="https://github.com/user-attachments/assets/f693def1-cd0f-49fe-864c-b593d842d7c7" />
<img width="1198" height="881" alt="스크린샷 2025-08-28 223600 - 복사본" src="https://github.com/user-attachments/assets/da8847f0-f355-4a84-98a9-668322ff864f" />
<img width="1228" height="779" alt="스크린샷 2025-08-28 223550" src="https://github.com/user-attachments/assets/f43549e6-f8d7-42e8-8baf-55dfd1f0a651" />
<img width="1201" height="888" alt="스크린샷 2025-08-28 223543" src="https://github.com/user-attachments/assets/c58b8243-e410-4444-8971-7b28031b1563" />
<img width="1308" height="787" alt="스크린샷 2025-08-28 223538" src="https://github.com/user-attachments/assets/dce5718b-84bf-45f2-bda6-d146fe0952af" />

## 🚀 실행 방법

### 1. 환경 준비
```bash
# Docker Desktop이 실행되어 있는지 확인
# Java 17 이상 설치 확인
java -version
```

### 2. Kafka 환경 시작
```bash
# 포트 충돌 방지 및 Kafka 클러스터 시작
start-kafka.bat
```

### 3. 애플리케이션 실행
```bash
# Windows
gradlew.bat bootRun

# 또는 IDE에서 KafkaVotingApplication 클래스 실행
```

## 📋 API 테스트

### 투표 생성
```bash
curl -X POST http://localhost:8080/api/votes/polls \
  -H "Content-Type: application/json" \
  -d '{
    "title": "좋아하는 프로그래밍 언어",
    "description": "가장 선호하는 언어를 선택하세요",
    "options": ["Java", "Python", "JavaScript", "Go"]
  }'
```

### 투표 참여
```bash
curl -X POST http://localhost:8080/api/votes/polls/1/vote \
  -H "Content-Type: application/json" \
  -d '{
    "optionId": 1,
    "userId": "user123"
  }'
```

### 투표 결과 조회
```bash
curl http://localhost:8080/api/votes/polls/1
```

## 🛠️ 기술 스택

- **Backend**: Spring Boot 3.x, Spring Kafka, Spring Data JPA
- **Database**: H2 (개발용), MySQL (프로덕션용)
- **Message Queue**: Apache Kafka
- **Cache**: Redis
- **Build**: Gradle

## 📊 아키텍처

1. **Vote API** → Kafka Producer → `vote-events` 토픽
2. **Vote Consumer** → 이벤트 소비 → 데이터베이스 업데이트
3. **실시간 결과** → API 조회로 확인

## 🔧 유틸리티

- `start-kafka.bat`: Kafka 환경 시작
- `kill-port.bat [포트]`: 특정 포트 프로세스 종료
- `docker-compose.yml`: Kafka, Zookeeper, Redis 구성

## 📝 개발 가이드

자세한 개발 가이드는 [CLAUDE.md](CLAUDE.md)를 참고하세요.
