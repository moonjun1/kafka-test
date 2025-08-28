# Kafka 실시간 투표 시스템 개발 가이드

## 🚀 개발 환경 설정

### 필수 의존성
- Java 17+
- Spring Boot 3.x
- Lombok
- Spring Data JPA
- Spring Kafka
- MySQL
- Redis

### 포트 관리
```bash
# 포트 사용 중인 프로세스 확인 및 종료
netstat -ano | findstr :8080
taskkill /PID <프로세스ID> /F

# 또는 포트 자동 변경 (application.yml)
server:
  port: 0  # 사용 가능한 포트 자동 할당
```

## 📝 개발 진행 순서

### 1단계: 기본 프로젝트 구조
- Spring Boot 프로젝트 생성
- Lombok 설정
- 기본 엔티티 및 컨트롤러 구성

### 2단계: Kafka 연동
- Producer/Consumer 설정
- 투표 이벤트 처리
- 실시간 데이터 전송

### 3단계: 실시간 기능
- WebSocket 연동
- 투표 결과 실시간 업데이트
- 채팅 기능 구현

## 🛠️ 주요 컴포넌트

### Vote Service
- 투표 생성/참여
- 중복 투표 방지
- Kafka 이벤트 발행

### Chat Service  
- 실시간 채팅
- 메시지 필터링
- 사용자 상태 관리

### Analytics Service
- 투표 결과 집계
- 통계 데이터 수집
- 모니터링 메트릭

## 📊 데이터베이스 구조

### Vote 테이블
- id, title, description, created_at
- options (투표 선택지)
- votes (투표 기록)

### Chat 테이블  
- message_id, poll_id, user_id
- message, timestamp

## 🔧 유틸리티 설정

### 린트/타입체크 명령어
```bash
# 빌드 및 테스트
./gradlew clean build
./gradlew test

# 정적 분석 (선택사항)
./gradlew checkstyleMain
```

### Git 커밋 가이드
```bash
# 기능 추가
git commit -m "feat: 실시간 투표 기능 구현"

# 버그 수정  
git commit -m "fix: 중복 투표 방지 로직 개선"

# 리팩토링
git commit -m "refactor: 투표 서비스 구조 개선"
```

## 🚀 실행 방법

### 1단계: Kafka 환경 시작
```bash
start-kafka.bat
```

### 2단계: 애플리케이션 실행  
```bash
start-app.bat
# 또는
gradlew.bat bootRun
```

### 3단계: 웹 브라우저 접속
```
http://localhost:8080
```

## 🎨 프론트엔드 기능

### 주요 화면
- **투표 목록**: 등록된 모든 투표 확인
- **투표 상세**: 실시간 결과 차트와 투표 참여
- **투표 생성**: 새로운 투표 만들기

### 실시간 기능
- 5초마다 자동 결과 업데이트
- Chart.js 기반 도넛 차트
- 반응형 디자인 (모바일 지원)

## 📋 개발 체크리스트

- [x] 기본 프로젝트 생성
- [x] Kafka 환경 구성  
- [x] 투표 API 구현
- [x] 프론트엔드 UI 구현
- [x] 실시간 결과 표시
- [x] 투표 생성/참여 기능
- [ ] 채팅 기능 추가
- [ ] 관리자 대시보드
- [ ] 테스트 작성
- [ ] 성능 최적화