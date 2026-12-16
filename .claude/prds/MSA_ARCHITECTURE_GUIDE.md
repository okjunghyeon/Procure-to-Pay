# MSA 아키텍처 가이드

> 연근마켓 프로젝트 구조를 바탕으로, 통상적이고 안정적인 방식으로 보완한 설계 가이드.
> 원본과 달라진 부분은 마지막 "5. 원본 대비 변경점"에 정리한다.

## 1. 아키텍처 구조

```
Client ─▶ API Gateway ──▶ account / domain / payment / settlement / ai
             │ JWT 검증 → X-User-Id 헤더 주입 (외부에서 들어온 같은 헤더는 제거)
서비스 ↔ 서비스 : HTTP 동기 호출 (조회 전용, 타임아웃 + Circuit Breaker)
서비스 → Kafka → 서비스 : 상태 변경 전파 (Transactional Outbox + 멱등 Consumer)
각 서비스 DB ─(이벤트)─▶ Elasticsearch, 벡터 DB (조회용 저장소)
```

| 서비스 | 책임 | 소유 DB |
|---|---|---|
| gateway-service | 라우팅, JWT 인증, 권한 체크 | - |
| account-service | 회원, 인증/토큰 | account DB |
| domain-service | 상품, 주문, 장바구니, 리뷰, 검색 | domain DB, ES |
| payment-service | 결제(PG), 환불, 예치금 | payment DB |
| settlement-service | 정산 (Spring Batch) | settlement DB |
| ai-service | 추천 (RAG) | 벡터 DB |

**원칙**
- **Database per Service**: 서비스는 자기 DB만 읽고 쓴다. 다른 서비스 데이터가 필요하면 API로 조회하거나, 이벤트를 받아 자기 DB에 복제해 둔다.
- 강하게 엮인 도메인(상품·주문·장바구니)은 한 서비스에 묶어도 된다. 대신 나중에 분리할 수 있게 패키지를 도메인별로 나눈다.

## 2. 사용 기술

| 영역 | 기술 |
|---|---|
| 기본 | Java 21, Spring Boot 3.5, Spring Cloud 2025.0 |
| Gateway | Spring Cloud Gateway |
| 서비스 디스커버리 | **Kubernetes Service DNS** (k8s에 배포하므로 Eureka는 쓰지 않음. k8s를 안 쓰면 Eureka) |
| 동기 통신 | OpenFeign 또는 Spring `RestClient` + HTTP Interface(`@HttpExchange`), Resilience4j |
| 비동기 통신 | Apache Kafka (spring-kafka), Transactional Outbox |
| 저장소 | MySQL(서비스별 스키마), Redis, Elasticsearch |
| 관측성 | Micrometer Tracing(OpenTelemetry) + Zipkin/Tempo, Prometheus + Grafana, ELK |
| 배포 | Docker, Kubernetes, GitHub Actions, ArgoCD |

## 3. 구현 형태

### 3.1 프로젝트 구조
- 모노레포에 서비스마다 독립된 Gradle 프로젝트를 둔다. 공통 모듈은 `settings.gradle`에서 포함한다.
- 공통 모듈은 역할별로 작게 나눈다.
  - `common-contract`: Kafka 메시지 스키마(Envelope + payload record)
  - `common-web`: 공통 응답 포맷, 예외 기반 클래스, 헤더 상수
  - 도메인 예외 코드나 엔티티는 각 서비스 안에 둔다. 공통 모듈이 바뀌면 모든 서비스를 다시 배포해야 하기 때문이다.

### 3.2 인증
- Gateway가 JWT 서명, 만료, 권한(`requiredRole`)을 검증한 뒤 `X-User-Id`, `X-User-Roles` 헤더를 붙인다.
- **외부 요청에 붙어 온 `X-User-*` 헤더는 Gateway에서 먼저 지운다.** 지우지 않으면 클라이언트가 헤더를 위조할 수 있다.
- 서비스 포트는 클러스터 내부에서만 접근 가능하게 한다(k8s ClusterIP, NetworkPolicy).
- `X-Request-Id`는 요청 추적용 ID로만 쓴다(통상적인 의미). 사용자 ID 전달에 쓰지 않는다.

### 3.3 동기 통신 (HTTP)
- **조회와 검증에만 쓴다.** 예: 판매자 권한 확인, 결제 전 주문 금액 확인
- 다른 서비스의 상태를 바꾸는 일(예: 결제 완료 → 주문 상태 변경)은 동기 호출 대신 **이벤트로 처리한다**(3.4).
- 구현 규칙
  - 주소: `http://account-service:8080` (k8s Service DNS)
  - 서비스 간 전용 API는 `/internal/**` 경로에 두고, Gateway에서는 라우팅하지 않는다.
  - 사용자 컨텍스트는 `RequestInterceptor`로 `X-User-Id` 헤더를 그대로 넘긴다. URL path에 userId를 넣지 않는다.
  - 모든 클라이언트에 **connect/read 타임아웃**을 지정한다(예: 1초 / 3초).
  - **Resilience4j**를 적용한다. Circuit Breaker와 fallback은 기본이고, Retry는 조회(GET)처럼 여러 번 호출해도 결과가 같은 요청에만 건다.
  - ErrorDecoder로 HTTP 상태 코드를 호출하는 쪽의 도메인 예외로 바꾼다.

### 3.4 비동기 통신 (Kafka)

**토픽 예시**

| 토픽 | 발행 | 구독 | 용도 |
|---|---|---|---|
| `user.signed-up` | account | domain(장바구니 생성), payment(예치금 계좌 생성) | 가입 후속 처리 |
| `product.changed` | domain | domain 검색 모듈(ES), ai(벡터 DB) | 조회용 저장소 동기화 |
| `payment.completed` / `payment.failed` | payment | domain(주문 상태 변경), settlement(정산 데이터 적재) | 결제 결과 전파 |
| `order.confirmed` | domain | settlement | 구매 확정 → 정산 대상 등록 |

- 이름은 `<도메인>.<과거형 사건>` 형태의 **Event**로 통일한다. 받는 쪽이 각자 무엇을 할지 정한다(Choreography 방식 Saga).

**메시지 형식 (Envelope)**
```json
{ "eventId": "uuid", "eventType": "payment.completed", "version": 1,
  "occurredAt": "2026-01-01T00:00:00Z", "aggregateId": "order-123", "payload": { ... } }
```
- `eventId`는 Consumer에서 중복을 막는 데 쓰고, `version`은 스키마를 바꿀 때 하위 호환을 판단하는 데 쓴다.
- Java 클래스명을 타입 헤더로 쓰지 않는다. `eventType` 값이나 `spring.json.type.mapping`으로 타입을 연결한다.

**Producer: Transactional Outbox**
1. 비즈니스 데이터와 outbox 행(`topic`, `key`, `payload`, `status`)을 **같은 트랜잭션**으로 저장한다.
2. 별도 Relay가 outbox를 읽어 Kafka로 발행하고, 성공하면 상태를 바꾼다. Relay는 주기적으로 DB를 읽는 스케줄러 방식이나, DB 변경 로그를 읽는 **Debezium CDC** 방식으로 만든다.
3. 트랜잭션 안에서 `kafkaTemplate.send()`를 직접 호출하지 않는다.
- 메시지 key는 aggregate ID로 준다. 같은 엔티티의 이벤트는 같은 파티션으로 가서 순서가 보장된다.
- Producer 설정: `acks=all`, `enable.idempotence=true`

**Consumer**
- `enable-auto-commit=false`, `AckMode.RECORD`로 처리가 끝난 뒤에 커밋한다.
- `ErrorHandlingDeserializer`를 쓰고, 재시도는 `DefaultErrorHandler`(지수 백오프)로 한다. 끝까지 실패한 메시지는 **모든 Consumer에서** `<topic>.DLT`로 보낸다.
- 리스너에서 예외를 삼키거나, 먼저 ack하고 예외를 던지지 않는다. 그렇게 하면 재시도와 DLT가 동작하지 않는다.
- **멱등 처리**: `processed_event(event_id PK)` 테이블에 기록하는 일과 비즈니스 처리를 한 트랜잭션으로 묶는다. 이미 있는 `eventId`면 건너뛴다.
- group-id는 서비스마다 다르게 준다(서비스별로 같은 이벤트를 각자 모두 받음).

**토픽과 클러스터 운영**
- `auto.create.topics.enable=false`. 토픽은 인프라 코드(Strimzi `KafkaTopic` 등)로 관리한다. 애플리케이션 `NewTopic` 빈은 로컬 개발용으로만 쓴다.
- 운영 환경은 `replication.factor=3`, `min.insync.replicas=2`, 파티션은 처리량에 맞게 정한다.

### 3.5 결제 흐름 (Saga 예시)
```
1. domain : 주문 생성 (PAYMENT_PENDING)
2. payment: 주문 금액 조회(동기) → PG 승인 → 결제 저장 + outbox(payment.completed)
3. domain : payment.completed 구독 → 주문 PAYMENT_COMPLETED (멱등)
   ※ 결제 저장이 실패하면 PG 취소 API를 호출해 보상하고 payment.failed를 발행
4. domain : 구매 확정 → outbox(order.confirmed)
5. settlement: payment.completed, order.confirmed를 자기 DB에 쌓아 두고 배치로 정산
```
- 정산 배치가 다른 서비스 API로 대량 데이터를 가져오지 않는다. 이벤트로 미리 자기 DB에 쌓아 둔 데이터로 정산한다.

### 3.6 관측성
- Micrometer Tracing으로 HTTP와 Kafka 구간의 trace context를 잇는다(`observation-enabled: true`).
- `traceId`, `userId`를 MDC에 넣어 로그에 남긴다. 메트릭은 Prometheus로 수집한다(Consumer lag, Circuit Breaker 상태 포함).

## 4. 구현 체크리스트
- [ ] 서비스별 DB 분리, 다른 서비스 DB 직접 조회 금지
- [ ] Gateway에서 외부 `X-User-*` 헤더 제거 후 다시 주입
- [ ] 동기 호출: 조회 전용, `/internal/**` 경로, 타임아웃, Circuit Breaker
- [ ] 상태 변경 전파: Outbox + Relay → Kafka
- [ ] Event Envelope(`eventId`, `version`) 사용
- [ ] Consumer: 처리 후 커밋, 멱등 테이블, DLT
- [ ] 운영 Kafka: `acks=all`, 복제 3, 토픽은 IaC로 관리

## 5. 원본 대비 변경점

| 항목 | 원본 | 변경 | 이유 |
|---|---|---|---|
| 서비스 디스커버리 | Eureka와 k8s DNS를 섞어 씀 | k8s Service DNS 하나로 통일 | k8s가 이미 디스커버리와 로드밸런싱을 함. 두 가지를 섞으면 운영 포인트만 늘어남 |
| 사용자 헤더 | `X-Request-Id`에 userId를 담음, 위조 방어 없음 | `X-User-Id`, 외부 헤더 제거 | `X-Request-Id`는 원래 요청 추적용 ID. 헤더 위조 방지 |
| 내부 API | userId를 path로 받음, 외부에도 노출됨 | `/internal/**` + 헤더 전파 | 다른 사람의 userId로 호출하는 것을 막음 |
| 상태 변경 | 결제 → 주문 상태를 Feign으로 동기 변경 | `payment.completed` 이벤트 | 원격 호출은 로컬 트랜잭션으로 롤백되지 않아 두 서비스 상태가 어긋날 수 있음 |
| 장애 대응 | 타임아웃, Circuit Breaker 없음 | 타임아웃 + Resilience4j | 호출받는 서비스가 느려지면 호출하는 쪽까지 같이 멈춤 |
| 이벤트 발행 | 트랜잭션 안에서 직접 발행 / 커맨드별 전용 outbox | 범용 outbox(topic, payload) + Relay | 커밋 전 발행(유령 이벤트)과 유실을 모두 막음 |
| 메시지 종류 | Command(`cart-command`)와 Event 혼용 | Event 하나로 통일 | 발행하는 쪽이 받는 쪽의 작업을 몰라도 됨 |
| 메시지 형식 | 공유 Java record, eventId 없음 | Envelope(`eventId`, `version`) | 중복 판별과 스키마 변경 대응 |
| Consumer 오류 처리 | 먼저 ack하고 예외를 던지거나 삼킴, DLT는 일부에만 | 처리 후 커밋, 모든 Consumer에 DLT | 실패 메시지가 소리 없이 사라지는 것을 막음 |
| 멱등성 | "이미 존재" 예외에 의존 | `processed_event` 테이블 | 모든 처리에 적용할 수 있는 일반적인 방법 |
| 정산 | 배치가 Feign으로 결제 내역을 대량 조회 | 이벤트로 자기 DB에 적재 후 배치 | 서비스 간 대량 HTTP 전송과 강결합 제거 |
| Kafka 운영 | 파티션 1, 복제 1, 서비스마다 `NewTopic` 선언 | 복제 3, `acks=all`, IaC로 토픽 관리 | 브로커 하나가 죽으면 데이터가 유실됨 |
