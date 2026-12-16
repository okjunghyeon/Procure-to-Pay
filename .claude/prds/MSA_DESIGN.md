# MSA 설계

> 구현 범위는 `PRD.md`, 일반 원칙은 `MSA_ARCHITECTURE_GUIDE.md`, 코드 작성 규칙은 `backend/.claude/CLAUDE.md` 를 따른다.
> 이 문서는 서비스 경계와 서비스 간 규격(이벤트, 내부 API, Gateway, JWT)을 정한다. 규격을 바꾸면 이 문서를 먼저 고친다.

## 1. 서비스

```
Client ─▶ gateway-service ──▶ member-service / request-service / procurement-service
             JWT(RS256) 검증 → X-User-* 헤더 주입 (외부에서 온 같은 헤더는 제거)
request·procurement ─(내부 API, 조회 전용)─▶ member
request ⇄ procurement : RabbitMQ 이벤트 (Outbox + 멱등 Consumer)
```

| 서비스 | 포트 | DB 스키마 | 기본 패키지 | 책임 |
|---|---|---|---|---|
| gateway-service | 8080 | - | `com.procuretopay.gateway` | 라우팅, JWT 검증, `X-User-*` 헤더 주입, 경로별 역할 검사 |
| member-service | 8081 | `member_db` | `com.procuretopay.member` | 로그인·토큰 발급, 사용자·역할·상위 결재자, 품목·협력사 기준정보 |
| request-service | 8082 | `request_db` | `com.procuretopay.request` | 구매요청(PR), 결재선·결재 |
| procurement-service | 8083 | `procurement_db` | `com.procuretopay.procurement` | 승인 PR 스냅샷, RFQ·투찰·낙찰, PO·입고, 송장·매칭 |

- 외부에 여는 포트는 Gateway(8080)뿐이다. 다른 서비스는 Compose·k3s 내부 네트워크에서만 접근하고, 주소는 `http://<서비스명>:<포트>` 로 쓴다.
- MySQL 인스턴스는 하나를 쓰고, 서비스마다 스키마와 계정을 따로 둔다. 다른 서비스 스키마에는 권한을 주지 않는다.

**소유 테이블 (개요)**

| 서비스 | 테이블 |
|---|---|
| member | `member`(`manager_id` 포함), `member_role`, `refresh_token`, `item`, `supplier` |
| request | `purchase_request`, `purchase_request_item`, `approval_step`, `outbox`, `processed_event` |
| procurement | `approved_purchase_request`, `approved_purchase_request_item`, `rfq`, `rfq_item`, `rfq_supplier`, `bid`, `bid_item`, `purchase_order`, `purchase_order_item`, `goods_receipt`, `goods_receipt_item`, `invoice`, `invoice_item`, `outbox`, `processed_event` |

- 다른 서비스의 데이터는 ID 컬럼으로만 참조하고(예: `purchase_request.requester_id`, `rfq_supplier.supplier_id`), 화면·검증에 필요한 값은 저장 시점의 스냅샷 컬럼으로 둔다(예: `purchase_request_item.item_name`, `rfq_supplier.supplier_name`).

## 2. 이벤트 (RabbitMQ)

### 2.1 공통 규칙
- Exchange: `procure.events` (topic, durable). 라우팅 key는 이벤트 이름(`eventType`)과 같다.
- 큐: `<구독 서비스>.<이벤트 이름>` (예: `procurement.purchase-request.approved`). 큐마다 DLX `procure.events.dlx` 와 DLQ `<큐 이름>.dlq` 를 둔다.
- 메시지 본문은 Envelope 형식이고, `aggregateId` 는 PR ID다. Java 클래스명을 타입 헤더로 쓰지 않는다.
  ```json
  { "eventId": "uuid", "eventType": "purchase-request.approved", "version": 1,
    "occurredAt": "2026-01-01T00:00:00Z", "aggregateId": "42", "payload": { } }
  ```
- Producer: 비즈니스 데이터와 `outbox`(event_id, event_type, aggregate_id, payload, status, created_at, published_at) 행을 같은 트랜잭션에 저장한다. 스케줄러 Relay가 `PENDING` 행을 publisher confirm으로 발행하고 `PUBLISHED` 로 바꾼다. 트랜잭션 안에서 직접 발행하지 않는다.
- Consumer: `processed_event(event_id PK)` 기록과 비즈니스 처리를 한 트랜잭션으로 묶고, 이미 있는 `eventId` 는 건너뛴다. 리스너가 정상 종료한 뒤에 ack하고, 지수 백오프로 재시도한 뒤에도 실패하면 reject해 DLQ로 보낸다. 예외를 삼키지 않는다.

### 2.2 이벤트 목록

| 이벤트 (라우팅 key) | 발행 → 구독 | 발행 시점 | 구독 측 처리 |
|---|---|---|---|
| `purchase-request.approved` | request → procurement | PR 최종 승인 | 승인 PR 스냅샷 저장 (RFQ 생성 기준) |
| `rfq.published` | procurement → request | RFQ 공고 | PR → 발주진행 |
| `purchase-order.issued` | procurement → request | PO 발행 | PR → 발주완료 |
| `goods-receipt.completed` | procurement → request | 입고 검수 등록 | PR → 입고완료 |

**payload**

| 이벤트 | 필드 |
|---|---|
| `purchase-request.approved` | `purchaseRequestId`, `requesterId`, `requesterName`, `title`, `totalAmount`, `approvedAt`, `items[]`: `itemId`, `itemCode`, `itemName`, `unit`, `quantity`, `estimatedUnitPrice`, `desiredDeliveryDate` |
| `rfq.published` | `purchaseRequestId`, `rfqId`, `publishedAt` |
| `purchase-order.issued` | `purchaseRequestId`, `purchaseOrderId`, `issuedAt` |
| `goods-receipt.completed` | `purchaseRequestId`, `purchaseOrderId`, `goodsReceiptId`, `completedAt` |

- request-service는 PR 상태를 앞으로만 옮긴다(승인 → 발주진행 → 발주완료 → 입고완료). 현재 상태가 이미 같거나 더 뒤면 처리하지 않고 성공으로 끝낸다. PO 거절 후 RFQ를 다시 공고해 `rfq.published` 가 다시 오는 경우도 이 규칙으로 처리한다.
- 필드를 추가하는 변경은 `version` 을 유지하고, 필드 삭제·의미 변경은 `version` 을 올린다.

## 3. 내부 API (`/internal/**`)

- Gateway가 라우팅하지 않는 서비스 간 전용 API다. 조회와 검증에만 쓴다.
- 호출하는 쪽은 받은 `X-User-*` 헤더를 그대로 전달하고, path에 사용자 ID를 넣지 않는다.
- 응답은 외부 API와 같은 `BaseResponse` / `ErrorDetail` 형식이다. 호출하는 쪽은 `errorCode` 를 자기 도메인 예외로 바꾼다.
- 클라이언트 타임아웃은 connect 1초 / read 3초로 두고, Circuit Breaker를 적용한다. 재시도는 GET에만 건다.

| API | 제공 → 호출 | 용도 | 응답 `data` |
|---|---|---|---|
| `GET /internal/items?ids=1,2` | member → request | PR 품목 검증·스냅샷 | `[{ id, code, name, unit, category }]` |
| `GET /internal/members/me/approval-line?steps=N` | member → request | PR 제출 시 결재선 지정 | `{ approvers: [{ step, memberId, name }] }` |
| `GET /internal/suppliers?ids=1,2` | member → procurement | RFQ 대상 거래 상태 확인·상호 스냅샷 | `[{ id, name, businessNumber, status }]` |

- `approval-line`: `X-User-Id` 의 사용자부터 상위 결재자(`manager_id`)를 `steps` 단계만큼 따라간다. 단계 수(`steps`)는 request-service가 총액으로 정한다(1천만 원 미만 1, 이상 2).
  - 실패 응답 `errorCode`
    - `APPROVAL_LINE_INCOMPLETE`: 상위 결재자가 모자람
    - `APPROVER_ROLE_REQUIRED`: 결재자에게 APPROVER 역할이 없음
    - `SELF_APPROVAL_NOT_ALLOWED`: 결재자가 요청자 본인임
- `ids` 중 없는 ID가 있으면 404 `ITEM_NOT_FOUND` / `SUPPLIER_NOT_FOUND`. 거래 상태 판단(거래중지 거부)은 호출하는 쪽이 한다.

## 4. Gateway

### 4.1 라우팅과 접근 규칙

| 경로 | 서비스 | 접근 |
|---|---|---|
| `/api/auth/**` | member | 인증 제외 (로그인, 토큰 재발급) |
| `/api/members/me` | member | 인증된 사용자 |
| `/api/admin/**` | member | `ADMIN` (사용자·역할·상위 결재자, 품목·협력사 관리) |
| `/api/items/**`, `/api/suppliers/**` | member | 사내 사용자 (조회) |
| `/api/purchase-requests/**` | request | `REQUESTER` |
| `/api/approvals/**` | request | `APPROVER` |
| `/api/approved-purchase-requests/**`, `/api/rfqs/**`, `/api/purchase-orders/**`, `/api/goods-receipts/**`, `/api/invoices/**` | procurement | `BUYER` |
| `/api/supplier/**` (`/rfqs`, `/bids`, `/purchase-orders`, `/invoices`) | procurement | 협력사 사용자 (`X-User-Type: SUPPLIER`) |
| `/internal/**` | - | 차단 (404) |

- Gateway는 경로 단위로 역할과 사용자 유형만 검사한다. 역할 중 하나라도 맞으면 통과하며, 역할 계층은 두지 않는다(ADMIN이 다른 역할을 자동으로 갖지 않는다).
- 데이터 단위 검사는 서비스가 한다: 본인 PR 여부, 내 결재 차례 여부, 협력사 소속(`X-Supplier-Id`)과 RFQ 대상·PO·송장의 일치 여부.
- 협력사 전용 API를 `/api/supplier/**` 로 모아, 협력사 사용자가 사내 경로에 접근하지 못하게 한다.

### 4.2 헤더 규격
Gateway는 들어온 요청의 `X-User-*`, `X-Supplier-Id` 헤더를 먼저 지운 뒤, 검증한 토큰 값으로 다시 넣는다.

| 헤더 | 값 | 예 |
|---|---|---|
| `X-User-Id` | 회원 ID | `12` |
| `X-User-Type` | `INTERNAL` / `SUPPLIER` | `INTERNAL` |
| `X-User-Roles` | 역할, 쉼표 구분 (협력사는 빈 값) | `REQUESTER,APPROVER` |
| `X-Supplier-Id` | 협력사 ID (협력사 사용자만) | `3` |

- 각 서비스는 common-web의 헤더 인증 필터로 이 헤더를 읽는다. 서비스 포트는 외부에 열지 않으므로 Gateway를 거치지 않은 헤더는 들어오지 않는다.

## 5. JWT

- member-service만 비밀 키로 서명(RS256)하고, Gateway는 공개 키로 검증한다. 다른 서비스는 토큰을 다루지 않는다.

| 클레임 | 값 | 비고 |
|---|---|---|
| `sub` | 회원 ID (memberId) | 문자열 |
| `category` | `access` / `refresh` | Gateway는 `access` 만 통과시킨다 |
| `memberType` | `INTERNAL` / `SUPPLIER` | Access 토큰만 |
| `roles` | `["REQUESTER", "APPROVER", "BUYER", "ADMIN"]` 중 보유 역할 | Access 토큰만. 협력사는 빈 배열 |
| `supplierId` | 협력사 ID | Access 토큰, 협력사 사용자만 |

- 역할·소속이 바뀌면 다음 토큰 재발급부터 반영된다. Access 토큰 만료 시간을 짧게 유지한다.
