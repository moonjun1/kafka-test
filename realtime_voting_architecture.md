# 실시간 투표 + 채팅 + 모니터링 시스템 아키텍처

## 🏗️ 전체 시스템 아키텍처

```
┌─────────────────────────────────────────────────────────────────┐
│                        Frontend Layer                           │
├─────────────────┬─────────────────┬─────────────────────────────┤
│   투표 UI       │    채팅 UI      │     관리자 대시보드         │
│ (실시간 차트)   │  (실시간 메시지) │   (모니터링 + 관리)          │
└─────────────────┴─────────────────┴─────────────────────────────┘
                         │ WebSocket/SSE
┌─────────────────────────┼─────────────────────────────────────────┐
│                    Gateway Layer                                │
├─────────────────────────┼─────────────────────────────────────────┤
│              Spring Cloud Gateway                              │
│                 (라우팅 + 인증)                                 │
└─────────────────────────┼─────────────────────────────────────────┘
                         │ HTTP/WebSocket
┌─────────────────────────┼─────────────────────────────────────────┐
│                   Service Layer                                │
├─────────────────┬───────┼───────┬─────────────┬───────────────────┤
│   Vote API      │  Chat API     │ Admin API   │ Notification      │
│ (투표 생성/참여) │ (메시지 송수신) │(투표 관리)  │   Service         │
└─────────────────┴───────┼───────┴─────────────┴───────────────────┘
                         │
           ┌──────────────┼──────────────┐
           │         Kafka Cluster       │
           ├──────────────┼──────────────┤
           │  vote-events │ chat-messages│
           │poll-created  │ user-joined  │
           │poll-closed   │ user-left    │
           │system-alerts │              │
           └──────────────┼──────────────┘
                         │
┌─────────────────────────┼─────────────────────────────────────────┐
│                Consumer Services                                │
├─────────────────┬───────┼───────┬─────────────┬───────────────────┤
│  Vote Counter   │  Chat Handler │Analytics    │  Alert Manager    │
│   Service       │   Service     │ Service     │    Service        │
│(실시간 집계)     │(채팅방 관리)   │(통계 수집)  │  (시스템 알림)    │
└─────────────────┴───────┼───────┴─────────────┴───────────────────┘
                         │
┌─────────────────────────┼─────────────────────────────────────────┐
│                   Data Layer                                   │
├─────────────────┬───────┼───────┬─────────────┬───────────────────┤
│    MySQL        │    Redis      │ ElasticSearch│   InfluxDB        │
│(투표/사용자 정보) │ (실시간 캐시) │(채팅 로그)   │ (메트릭 데이터)   │
└─────────────────┴───────┼───────┴─────────────┴───────────────────┘
```

## 📊 Kafka Topics 설계

### 투표 관련 토픽

| Topic | Partitions | 용도 | 키 전략 |
|-------|------------|------|---------|
| `vote-events` | 6 | 투표 참여 이벤트 | `pollId` |
| `poll-lifecycle` | 3 | 투표 생성/수정/종료 | `pollId` |
| `vote-results` | 6 | 집계된 투표 결과 | `pollId` |

### 채팅 관련 토픽

| Topic | Partitions | 용도 | 키 전략 |
|-------|------------|------|---------|
| `chat-messages` | 12 | 채팅 메시지 | `pollId` |
| `user-activities` | 6 | 사용자 입장/퇴장/활동 | `userId` |

### 모니터링 관련 토픽

| Topic | Partitions | 용도 | 키 전략 |
|-------|------------|------|---------|
| `system-metrics` | 3 | 시스템 성능 메트릭 | `metricType` |
| `application-logs` | 6 | 애플리케이션 로그 | `serviceId` |
| `system-alerts` | 3 | 시스템 알림/경고 | `alertType` |

## 🎯 핵심 기능 명세

### 1. 실시간 투표 시스템

**투표 이벤트 스키마:**
```json
{
  "eventType": "VOTE_CAST",
  "pollId": "poll-123",
  "optionId": "option-A", 
  "userId": "user-456",
  "timestamp": "2024-01-01T10:00:00Z",
  "sessionId": "session-789"
}
```

**처리 흐름:**
1. 사용자 투표 → Vote API
2. Vote API → `vote-events` 토픽으로 이벤트 발행
3. Vote Counter Service → 이벤트 소비 및 Redis 업데이트
4. Vote Counter Service → `vote-results` 토픽으로 결과 발행
5. Notification Service → 결과 소비 후 WebSocket으로 실시간 차트 업데이트

### 2. 실시간 채팅 시스템

**채팅 메시지 스키마:**
```json
{
  "messageType": "CHAT",
  "pollId": "poll-123",
  "userId": "user-456",
  "username": "김사용자",
  "message": "이 선택지가 좋네요!",
  "timestamp": "2024-01-01T10:00:00Z"
}
```

**처리 흐름:**
1. 채팅 입력 → Chat API
2. Chat API → `chat-messages` 토픽으로 메시지 발행
3. Chat Handler Service → 메시지 소비 및 채팅방별 필터링
4. Notification Service → WebSocket을 통한 실시간 채팅창 업데이트
5. Analytics Service → 채팅 통계 수집 (ElasticSearch 저장)

### 3. 관리자 모니터링

**시스템 메트릭 스키마:**
```json
{
  "metricType": "ACTIVE_USERS",
  "pollId": "poll-123", 
  "value": 1247,
  "timestamp": "2024-01-01T10:00:00Z",
  "tags": {
    "service": "vote-service",
    "environment": "production"
  }
}
```

**모니터링 대시보드 기능:**
- **실시간 지표**: 활성 사용자 수, 초당 투표 수 (TPS), 채팅 메시지 빈도
- **시스템 상태**: CPU/메모리 사용률, 네트워크 트래픽, 디스크 I/O
- **비즈니스 메트릭**: 투표 참여율, 채팅 활성도, 사용자 체류 시간
- **알림 관리**: 임계값 기반 자동 알림, 장애 감지 및 복구

## 🛠️ 마이크로서비스 구성

### 1. Vote Service (투표 핵심 서비스)

**책임:**
- 투표 생성, 수정, 삭제
- 투표 참여 처리 및 검증
- 중복 투표 방지

**Kafka 사용:**
- **Producer**: `vote-events`, `poll-lifecycle`
- **Consumer**: 없음

**기술 스택:**
- Spring Boot 3.x
- Spring Data JPA
- MySQL (투표 메타데이터)
- Redis (중복 투표 체크)

### 2. Chat Service (채팅 서비스)

**책임:**
- 채팅 메시지 처리
- 채팅방 관리 (투표별)
- 사용자 상태 관리 (온라인/오프라인)
- 메시지 필터링 (욕설, 스팸)

**Kafka 사용:**
- **Producer**: `chat-messages`, `user-activities`
- **Consumer**: `poll-lifecycle` (새 채팅방 생성)

**기술 스택:**
- Spring Boot 3.x
- WebSocket
- ElasticSearch (채팅 로그)

### 3. Analytics Service (분석 서비스)

**책임:**
- 실시간 통계 수집 및 계산
- 사용자 행동 분석
- 성능 메트릭 수집
- 대시보드용 데이터 가공

**Kafka 사용:**
- **Producer**: `system-metrics`
- **Consumer**: `vote-events`, `chat-messages`, `user-activities`

**기술 스택:**
- Spring Boot 3.x
- InfluxDB (시계열 데이터)
- Redis (실시간 캐시)

### 4. Notification Service (알림 서비스)

**책임:**
- WebSocket 연결 관리
- 실시간 푸시 알림 (투표 결과, 채팅)
- 이벤트 브로드캐스팅
- 사용자별 개인화된 알림

**Kafka 사용:**
- **Producer**: 없음
- **Consumer**: `vote-results`, `chat-messages`, `system-alerts`

**기술 스택:**
- Spring Boot 3.x
- WebSocket
- Redis (연결 상태 관리)

### 5. Admin Service (관리 서비스)

**책임:**
- 관리자 대시보드 API
- 시스템 설정 관리
- 모니터링 데이터 조회 및 시각화
- 사용자 및 투표 관리

**Kafka 사용:**
- **Producer**: `system-alerts`
- **Consumer**: `system-metrics`, `application-logs`

**기술 스택:**
- Spring Boot 3.x
- Spring Security
- MySQL (관리자 정보)

## 🎨 UI/UX 구성

### 사용자 화면

```
┌─────────────────────────────────────┐
│  🗳️ 실시간 투표: "좋아하는 프로그래밍 언어" │
├─────────────────────────────────────┤
│ ☐ Java      ████████████ 45% (234표)│
│ ☐ Python    ██████       32% (167표)│  
│ ☐ JavaScript ████        23% (119표)│
├─────────────────────────────────────┤
│ 💬 채팅 (실시간 토론) 👥 124명 참여중  │
│ 김개발: Java 스프링이 정말 좋아요!     │
│ 박코더: 파이썬이 더 간단한데?         │
│ 이프로: 자바스크립트는 어디든 쓸 수 있어서│
│ [메시지 입력창]              [전송]  │
└─────────────────────────────────────┘
```

### 관리자 대시보드

```
┌─────────────────────────────────────┐
│ 📊 실시간 시스템 모니터링             │
├─────────┬─────────┬─────────────────┤
│활성 사용자│ 1,247명 │ 📈 +12% (5분전)  │
│초당 투표수│ 23 TPS │ 📊 [실시간차트]   │ 
│채팅 메시지│ 156/분 │ 💬 [활동 로그]   │
│시스템상태 │ 정상   │ 🟢 모든 서비스   │
├─────────┴─────────┴─────────────────┤
│ 📋 활성 투표 관리                    │
│ • 프로그래밍 언어 선호도 (1,247 참여) │
│ • 점심 메뉴 투표 (89 참여)           │
│ • 회사 워크샵 장소 (234 참여)        │
└─────────────────────────────────────┘
```

## 🚀 구현 단계

### Phase 1: 기본 인프라 구성 (1-2주)
- Docker Compose로 Kafka + Zookeeper 환경 구축
- Spring Boot 기본 프로젝트 구조 생성
- 기본 투표 생성 및 참여 API 개발
- MySQL 스키마 설계 및 JPA 엔티티 구성

### Phase 2: 실시간 투표 시스템 (2-3주)
- Kafka Producer/Consumer 기본 설정
- 투표 이벤트 처리 로직 구현
- Redis를 활용한 실시간 결과 집계
- WebSocket을 통한 실시간 차트 업데이트

### Phase 3: 채팅 시스템 추가 (2주)
- 채팅 메시지 Kafka 처리
- 채팅방별 메시지 라우팅
- WebSocket 채팅 실시간 업데이트
- ElasticSearch 채팅 로그 저장

### Phase 4: 모니터링 및 관리자 기능 (2-3주)
- 시스템 메트릭 수집 및 InfluxDB 저장
- 관리자 대시보드 API 개발
- 실시간 모니터링 차트 구현
- 알림 시스템 구축

### Phase 5: 성능 최적화 및 확장 (1-2주)
- Kafka 파티셔닝 최적화
- 캐싱 전략 개선
- 로드 테스트 및 병목점 해결
- CI/CD 파이프라인 구축

## 🛡️ 보안 및 성능 고려사항

### 보안
- JWT 기반 사용자 인증
- 투표 조작 방지 (IP/세션 기반 제한)
- 채팅 메시지 XSS/CSRF 방지
- 관리자 권한 관리 (Role-based Access Control)

### 성능
- Redis 클러스터링 (고가용성)
- Kafka 파티션 전략 (부하 분산)
- WebSocket 연결 풀 관리
- 데이터베이스 인덱스 최적화

### 확장성
- 수평적 확장 가능한 마이크로서비스 구조
- 컨테이너 기반 배포 (Docker/Kubernetes)
- CDN을 활용한 정적 자원 서빙
- 로드 밸런서 설정

## 📋 기술 스택 정리

### Backend
- **Framework**: Spring Boot 3.x, Spring WebFlux
- **Message Queue**: Apache Kafka 3.x
- **Database**: MySQL 8.0, Redis 7.x, ElasticSearch 8.x, InfluxDB 2.x
- **Security**: Spring Security, JWT
- **API Gateway**: Spring Cloud Gateway

### Frontend
- **Framework**: React 18 또는 Vue 3
- **Real-time**: WebSocket, Server-Sent Events
- **Charts**: Chart.js, D3.js
- **UI Library**: Material-UI, Ant Design

### Infrastructure
- **Containerization**: Docker, Docker Compose
- **Monitoring**: Prometheus, Grafana, ELK Stack
- **CI/CD**: GitHub Actions, Jenkins
- **Cloud**: AWS/GCP (선택사항)

이 아키텍처를 통해 Kafka의 핵심 기능들 (Producer/Consumer, Topic 파티셔닝, Consumer Group 등)을 실제 프로젝트에서 체험하면서 실시간 시스템의 복잡성도 함께 학습할 수 있습니다.