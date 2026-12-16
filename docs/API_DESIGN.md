# 핵심 기능 API 설계 초안

> API-001 · 0.1.0 · Draft · 작성/수정 2026-12-13
> 작성: Codex · 담당/검토: 프로젝트 오너 · 목적: 현재 JPA 엔티티와 기능 설계를 연결하는 API 계약 검토. 구현·출시 승인 아님.

## 구현 진행 상태 (2026-12-16)

백엔드 전용 브랜치에 모집 게시·목록·상세·신청·신청 취소·거절·승인 초안을 추가했다. 목록은 지역, 모집 중 우선·시작 시각 정렬 및 양방향 차단·작성자 제한 필터를 적용한다. 상세 장소는 작성자 또는 현재 확정 참여자에게만 제공하고, 차단 관계라도 확정된 기존 그룹 참여자는 상세를 볼 수 있다(DEC-105). 공개 사진 URL 정책이 정해지지 않아 photo는 null이다. 페이지 기반 cursor는 요청의 지역·limit에 묶지만 데이터 변경 중 중복·누락을 보장하지 않는다.

승인은 작성자와 신청 소속·대기·최신 revision·진행 중 조건 변경·정원·시작 시각·양방향 차단·참여자 제한·시간 충돌을 확인한다. 첫 승인에서 확정 약속과 작성자·신청자 참여를 생성하고 마지막 자리에서는 모집 마감과 다른 대기 신청의 FULL 전이를 같은 트랜잭션으로 처리한다. 회원·모집·신청 잠금 및 승인 트랜잭션 READ_COMMITTED를 사용한다. 다른 확정 경로와 차단 변경 경로에도 동일한 잠금 순서가 적용되어야 전체 경합 안전성이 보장된다.

차단·제한의 현재 상태 테이블과 읽기 검사는 구현 초안이다. 제한의 운영 권한·취소 후속 처리, 차단 및 제한 이력의 보관·감사, 차단 변경과 다른 확정 경로의 경합 등 생명주기는 미완료다. 제한 active는 임시적인 전면 제한 표현이며 실제 운영 정책으로 확정하지 않았다. 모집의 선택 지역별 탐색 자격·현재 위치 탐색과 취소/종료 글 접근 범위도 추가 검토가 필요하다.

OAuth2 Resource Server의 issuer·audience 검증 및 외부 발급자/subject와 내부 회원 연결은 추가됐으나 실제 공급자·회원 연결 생성/폐기 및 실제 서명 통합 테스트가 미완료다. 멱등 처리 초안은 회원 행 잠금 후 회원·작업·키 해시별 요청 해시 및 성공 결과를 작업과 같은 트랜잭션에 저장한다. 보존 기간·처리 결과 조회·장애 복구 정책은 미완료다. 최초 신청 조건 보존과 알림도 미구현이다.

검증: 2026-12-16 별도 임시 MySQL 8 컨테이너와 H2를 사용한 전체 Gradle 테스트 36건 통과. MySQL에서는 마지막 자리 경합, 같은 신청자의 서로 겹치는 두 모집 승인, 동일 멱등 키 동시 재전송을 별도 트랜잭션으로 검증했다. 이 테스트들은 게이트 모의 대체를 사용하며 차단 변경과 승인 경쟁, 다른 확정 경로, 실제 JWT 공급자, 장애 복구를 검증하지 않는다. 임시 컨테이너는 종료했다.

2026-12-16 추가 구현: 본인 차단·해제 초안은 서로의 대기 신청과 대기 식사 제안을 종료하고 신청 종료 시 최신 식사 시작·종료의 불변 스냅샷을 보관한다. 양방향 차단은 별도 상태이며 한쪽의 해제는 상대의 차단을 해제하거나 종료된 신청·제안을 복원하지 않는다. 기존 그룹 확정 참여자 사이의 차단은 사전 확인을 요구하며 기존 참여는 유지한다. 신청 종료 표시 API는 차단 원인을 추론하지 않도록 다른 종료 사유와 함께 설계해야 하므로 아직 제공하지 않는다.

이용 제한은 내부 초안으로 1·7·30일, 개별 만료·해제 및 중복 제한 유지, 관련 대기 신청과 보낸·받은 대기 제안 종료를 구현했다. 운영자 권한 공급자가 없어 기본 구현은 항상 차단한다. 조치 결과에는 확정 약속 취소, 작성 모집 종료, 채팅 권한·통지 및 실패 재처리 등이 아직 남았음을 표시한다. 실패해도 제한을 유지하고 취소를 재처리하는 내구성 있는 처리와 이의 수용 시 중단은 미구현이며 지금 상태를 운영 가능한 제한으로 취급해서는 안 된다. 현재 제한 서비스는 공개 운영 API가 없다.

추가 검증(2026-12-16): H2와 격리된 MySQL 8에서 전체 테스트 40건 통과. 차단과 승인 동시 요청의 선행 결과 보존, 양방향 대기 신청·제안 종료, 그룹 차단 사전 확인, 제한 기간·중복 해제를 확인했다. 실제 JWT·운영자 권한, 제한 시 확정 약속 취소·실패 재처리, 차단 변경과 다른 모든 확정 경로의 경합은 검증하지 않았다. 임시 MySQL 컨테이너는 종료했다. 기존 DB에 새 상태와 필드를 적용하는 마이그레이션도 아직 없다.

**운영 API 미완료:** 차단·제한 데이터의 남은 생명주기, 다른 모든 확정 경로의 공통 동시성 규약, 인증 공급자 연동 및 미결 접근 정책이 준비되지 않아 안전 게이트가 조회와 쓰기를 모두 차단한다. 테스트에서만 게이트를 모의로 대체한다. 게이트를 제거하거나 무조건 허용으로 교체해서는 안 된다. 기존 명세는 아래와 같이 Draft다.

## 1. 설계 범위와 현재 상태

[README의 FR-CORE-01~07](../README.md)과 [결정 기록](DECISIONS.md)을 요구사항 기준으로, [DB-001 0.3.0](DATABASE_DESIGN.md) 및 현재 `backend/johbab` 엔티티를 참고했다. 경로·HTTP 메서드·필드명·페이징·오류 코드·상태 표시는 **제안**이며 제품 정책의 새로운 확정이 아니다. 기존 계약은 Draft이며 위 진행 상황에 기재된 범위만 구현되었다.

API는 엔티티마다 CRUD를 노출하지 않고 사용자 행동을 기준으로 구성한다. 회원·지역·모집·신청·직접 제안·약속·모집 조건 변경·채팅을 다룬다. 회원가입/로그인, 신고·차단 관리, 운영 제한, 알림 인프라의 상세 API는 이 문서 범위 밖이지만 기존 결정은 유효하며, 특히 **인증·차단·제한 검사와 알림 처리 없이는 핵심 API를 안전하게 출시할 수 없다**. [독립 리뷰](DATABASE_DESIGN_REVIEW.md)의 미해결 문제는 이 문서가 해결하거나 승인한 것으로 간주하지 않는다.

## 2. 공통 계약

### 표기와 응답

- 기준 경로는 `/api/v1` 제안. 모든 경로는 아래 표에서 기준 경로를 생략한다. 인증된 본인은 `me`로 표시한다. 인증 수단·토큰 갱신·회원가입은 미정이며 다음 API는 신뢰할 수 있는 인증 컨텍스트를 **전제**한다. 본인 ID나 감사 행위자는 요청 본문으로 받지 않는다.
- JSON은 camelCase. ID는 예시의 문자열로 전송한다. 서버의 BIGINT 범위가 JavaScript 안전 정수 범위를 넘을 수 있기 때문이다. 시각은 UTC 오프셋을 포함한 ISO 8601 문자열(예 `2026-12-20T03:00:00Z`)을 제안한다. 지역 시간대 처리·입력 간격은 미정이다. 저장 시 UTC로 변환한다.
- `필수`는 새 요청에서 값 필수, `선택`은 생략 가능, `nullable`은 명시적 null 허용을 뜻한다. PATCH는 **생략 = 유지, null = 삭제**이며 null 허용 필드만 지울 수 있다. 각 문자열 최대 길이는 아래와 DB-001의 임시 가정을 따른다. 문자 공백만 있는 필수 텍스트와 종료 ≤ 시작은 거절한다. 실제 허용 길이·최대 기간은 추후 확정한다.
- 기존 `ApiResponse<T>`를 그대로 사용한다: `{"success":true,"code":"","message":"요청에 성공했습니다.","data":{...}}`. 오류는 `{"success":false,"code":"C001","message":"잘못된 요청입니다.","data":null}`. 현재 공통 코드 C001~C005만 존재하며 아래 도메인 코드는 **추가 제안**이다. 기존 응답 클래스가 필드별 상세 오류를 제공한다고 가정하지 않는다.
- 목록 응답 data는 `{ "items": [], "nextCursor": null }`을 제안한다. query `limit`은 선택, 기본 20·최대 50이라는 API 설계 가정이며 실제 사용자 조사나 기존 결정값은 아니다. `cursor`는 서버가 발급한 불투명 토큰으로, 필터·정렬을 바꾸면 재사용하지 않는다. 정렬 동률과 데이터 변경 시 중복·누락 방지 방안은 구현 시 확인한다. 홈의 시작 후 노출과 동일 시각 순서는 미정이므로 임의로 정책화하지 않는다.
- 응답 코드: 성공 조회·변경 200, 생성 201과 `Location`, 본문 없는 성공 204는 사용하지 않고 기존 래퍼를 유지한다. 인증 실패 401, 권한 부족 403 또는 정보 은닉이 필요한 접근 불가 404, 잘못된 입력 400, 상태·시간 경합 409, 예상치 못한 오류 500. 차단·제한 사실과 타인의 일정 상세는 공개하지 않는다. 구체적인 예외 매핑은 구현이 필요하다.

### 공통 DTO

| 이름 | 필드 | 설명 |
|---|---|---|
| `MealTerms` | `startAt`, `endAt`, `food` | 모두 필수. 시작·종료는 ISO 시각, `food` 문자열 최대 200자 가정 |
| `AreaSummary` | `areaId`, `name` | 읍면동 식별자와 명칭. 구 단위 표기는 상위 행정구역 데이터 확정 후 제공 |
| `ProfileSummary` | `memberId`, `nickname`, `introduction`, `photo` | 소개·사진은 nullable. 공개 지역은 확인 유효 시 별도로 제공. 사진 URL/참조 형식 미정 |
| `RecruitmentCard` | `recruitmentId`, `title`, `mealTerms`, `area`, `confirmedCount`, `capacity`, `status` | 공식 만남 장소는 포함하지 않는다 |
| `OperationResult` | `operationId`, `state`, `resourceType`, `resourceId` | 결과 불명확 확인용. `state`: `PROCESSING`, `SUCCEEDED`, `FAILED`; 본인에게만 제공. 실패 세부 공개 범위는 별도 결정 |

각 API는 공통 DTO에 명시된 항목 외의 엔티티 전체를 직렬화하지 않는다. nullable 응답 필드는 아래에 따로 표시하며 누락 대신 null을 사용할지 일관되게 확정해야 한다. 쿼리 필터·요청 필드 외의 확장 필드는 허용 여부가 미정이다.

### 중복 요청과 결과 확인 — 구현 제안

생성 또는 확정 동작(모집 게시, 신청, 신청 승인, 직접 제안, 제안 수락, 조건 변경 제안·응답·철회, 참여·전체 취소)은 클라이언트가 생성한 `Idempotency-Key` 헤더를 전송한다. 키의 형식·보유 기간은 미정이다. 서버는 **인증 주체 + 동작 범위 + 키**를 유일하게 다루고 요청 본문 해시와 처리 상태·결과를 같은 트랜잭션으로 영속화한다. 같은 키·같은 본문은 진행 중 상태나 원래 완료 결과를 반환하고, 같은 키·다른 본문은 409 `IDEMPOTENCY_KEY_REUSED`를 제안한다. HTTP 응답이 불명확하면 원래 키로 결과를 확인하며 새 키로 재시도하지 않는다. 작업 레코드의 만료·복구와 키 노출 방지·접근 통제는 구현 전 결정해야 한다.

| 메서드·경로 | 요청 | 성공 data | 권한·규칙 |
|---|---|---|---|
| GET `/me/operations/by-key` | 헤더 `Idempotency-Key`, query `operationType` 필수 | `OperationResult` | 본인의 해당 동작만. 조회 실패/기록 만료와 실제 미처리를 혼동하지 않음; 저장소·보존 기간 미설계 |

**주의:** 작업 결과 저장 초안이 추가됐지만 작업 키 조회와 복구 절차는 아직 없다. 멱등 저장·처리 중 장애·응답 유실 복구가 완성되기 전에는 이 계약을 구현 완료라고 볼 수 없다.

### 오류 코드 제안

| HTTP | 코드 예시 | 의미·노출 범위 |
|---|---|---|
| 400 | C001 | 형식·길이·시각 순서 등 입력 오류 |
| 401 / 403 / 404 | C002 / C003 / C004 | 미인증 / 허용되지 않음 / 없거나 열람 불가; 상대의 차단·제한 여부를 유추시키지 않는 응답을 우선 검토 |
| 409 | `STATE_CHANGED` | 이미 처리·마감·만료·철회된 대상. 현재 조회 가능한 상태를 다시 확인 |
| 409 | `CAPACITY_REACHED` | 모집 정원 마감. 미승인 신청의 종료 사유는 권한별로 제공 |
| 409 | `TERMS_RECONFIRMATION_REQUIRED` | 대기 신청자가 최신 조건 확인 전 승인 불가 |
| 409 | `APPOINTMENT_CONFLICT` | **본인**의 일정 충돌이 확인될 때만 본인의 충돌 조회를 안내. 상대에게 충돌자·원인·상세를 노출하지 않고 일반 `CONFIRMATION_UNAVAILABLE` 사용 |
| 409 | `LOCATION_REVERIFICATION_REQUIRED` | 본인의 주 지역 확인이 필요해 새 모집을 게시할 수 없음 |
| 409 | `LOCATION_VERSION_CONFLICT` | 장소 수정 경쟁. 작성자에게만 최신 장소와 버전 제공 경로 안내 |
| 409 | `IDEMPOTENCY_KEY_REUSED` | 동일 키에 다른 요청 본문 |
| 500 | C005 | 내부 오류. 구현 시 공통 예외 처리 보완 필요 |

## 3. 엔드포인트 목록과 데이터 의존성

| 기능 | API 묶음 | 주 엔티티 | 선행 요건 / 근거 |
|---|---|---|---|
| 프로필·사람 찾기 | §4 | Member, MemberArea, Area | 인증·프로필 권한·차단/제한; DEC-046~053/191~196 |
| 지역 등록·확인 | §5 | Area, MemberArea | 행정구역 데이터, 서버 측 위치 검증; DEC-197~207/271 |
| 모집·신청 | §6 | Recruitment, RecruitmentRevision, RecruitmentApplication, Appointment, AppointmentMember | FR-CORE-01~04; 차단·정원·락·멱등성 |
| 직접 제안 | §7 | MealOffer, Appointment, AppointmentMember | FR-CORE-05/06; 대기 중복·차단·3일 대기 |
| 약속·조건 변경 | §8 | Appointment, AppointmentMember, ChangeProposal, ChangeResponse, RecruitmentRevision | FR-CORE-07; 동시성·변경 버전·알림 |
| 채팅 | §9 | ChatMessage, AppointmentMember | 확정 참여·취소 경계·차단 예외; 채팅 정책 미정 |

모집 등록이나 제안 발송만으로 다른 확정 일정과의 중복을 차단하지 않는다. 약속 생성 시점과 현재 엔티티의 `Appointment` 가정은 독립 리뷰 C1을 해결한 뒤 구현한다.

## 4. 프로필과 사람 찾기

| 메서드·경로 | 요청 | 성공 data | 권한·주요 규칙 |
|---|---|---|---|
| GET `/me/profile` | 없음 | `ProfileSummary` + `discoveryEnabled` | 본인. 미인증 401 |
| PATCH `/me/profile` | `nickname` 선택 최대 50, `introduction` 선택 nullable 최대 1000, `photo` 선택 nullable | 갱신된 내 프로필 | 본인. 사진 업로드·검증 방식 미정; 직접 저장소 경로를 무검증으로 받지 않는다 |
| PUT `/me/discovery` | `enabled` 필수 boolean | `{ "enabled": true }` | 본인이 노출 설정. 주 지역 확인 만료가 설정값을 자동 변경하지 않음(DEC-053/203) |
| GET `/members/{memberId}/profile` | 없음 | `ProfileSummary` + `publicArea` nullable | 탐색·모집·신청·확정 참여 등 접근 자격을 서버에서 확인. 노출 설정 OFF만으로 기존 활동의 적법한 접근을 막지 않음. 차단 그룹 예외 DEC-195/196 |
| GET `/discovery/members` | query `areaId` 필수, `cursor`, `limit` 선택 | `items: ProfileSummary[]`, `nextCursor` | 노출을 켠 사람 후보. 자기 자신·차단·제한 등 자격 검사. 한 명씩 보는 UI는 limit=1로 사용 가능. 추천·정렬 알고리즘 미정 |

프로필의 공개 지역은 유효한 주 지역의 **구 단위**만 노출하는 방향(DEC-192/203)이다. 현재 `Area`에는 상위 구역 정보가 없으므로 `publicArea` 형식과 데이터 소스는 미확정이다. 정확한 좌표·지역 확인 실패 이유·타인 신청 목록은 반환하지 않는다.

## 5. 지역 설정과 위치 확인

| 메서드·경로 | 요청 | 성공 data | 권한·주요 규칙 |
|---|---|---|---|
| GET `/areas` | query `search` 선택, `cursor`, `limit` 선택 | `items: AreaSummary[]`, `nextCursor` | 읍면동 검색. 코드 공급자·동명이인 구분·검색 순서는 미정 |
| GET `/areas/{areaId}/adjacent` | 없음 | `items: AreaSummary[]` | 수동 인접 탐색 후보. 인접 관계 제공 방식은 미정; 자동 확장하지 않음 |
| GET `/me/areas` | 없음 | `items: [{ area: AreaSummary, isPrimary, lastVerifiedAt, verificationStatus }]` | 최대 3개; `lastVerifiedAt` nullable. 상태는 `VALID`/`EXPIRED`/`UNVERIFIED` 제안. 90일 경계는 서버 계산 |
| POST `/me/areas` | `areaId` 필수 | `{ "area": AreaSummary, "isPrimary": false }` | 보조 지역 등록은 위치 확인 불필요. 최대 3개·중복 방지; 최초 등록도 자동 주 지역 지정하지 않는 제안 |
| DELETE `/me/areas/{areaId}` | 없음 | `data: null` | 본인의 등록 지역. 주 지역 제거의 허용 여부·마지막 지역 삭제 시 효과는 미정이므로 구현 전 확인 |
| POST `/me/areas/{areaId}/primary-verification` | `latitude`, `longitude` 필수 숫자 | `{ "area": AreaSummary, "lastVerifiedAt": "...", "verificationStatus": "VALID" }` | 현재 위치를 서버가 해당 동네와 검증한 성공 시 주 지역 지정/전환/재확인. 실패하면 기존 주 지역과 성공 시각 유지. 이미 등록되지 않은 지역 처리·검증 제공자·경계는 미정 |

위치 확인은 사용자 요청 시에만 기기 위치를 일시 전송하고 검증 후 정확한 좌표를 저장하거나 로그·추적 정보에 남기지 않는다(DEC-200~204). 서버는 클라이언트가 보낸 `verified=true`를 신뢰하지 않는다. 위치 위조 방지 수준과 지역 경계 판정 방법은 미정이다. 보조 지역·현재 위치를 통한 임시 탐색은 주 지역 만료와 별개다. 임시 현재 위치 탐색의 좌표 전달·수명은 별도 설계 필요하며 임의 등록하지 않는다.

## 6. 모집과 신청

### 모집글

| 메서드·경로 | 요청 | 성공 data | 권한·주요 규칙 |
|---|---|---|---|
| POST `/recruitments` | `title`, `mealTerms`, `areaId`, `capacity` 필수; `description`, `meetingPlace` 선택 nullable | `{ "recruitmentId", "status", "revisionId" }` | 인증 사용자. title 최대 200, description TEXT, 장소 최대 500은 DB 가정. capacity 2~4·작성자 포함. 유효한 주 지역 및 해당 모집 지역 자격 검증. 게시만으로 타 일정 충돌 차단하지 않음 |
| GET `/recruitments` | `areaId` 필수, `cursor`, `limit` 선택 | `items: RecruitmentCard[]`, `nextCursor` | 선택 지역만. DEC-261 모집 중 우선·상태별 시작 임박 순; 자동 지역 확장 없음. 본인 접근 권한·차단 검사 |
| GET `/recruitments/{recruitmentId}` | 없음 | `RecruitmentCard` + `description` nullable, `author: ProfileSummary`, `revisionId`, `meetingPlace` 조건부 | 장소는 작성자·현재 확정 참여자만. 승인 대기자·취소자에게 새 장소 미제공. 취소 사유도 별도 권한 검사 |
| PATCH `/recruitments/{recruitmentId}` | `title`, `description`, `capacity` 중 변경 값 | 갱신된 공개 상세 | 작성자만. capacity 2~4 및 현재 확정 인원 이상. 확정 인원과 같아지면 마감·기존 대기 종료를 원자적으로 처리. 재개는 별도. 제목·설명 변경 가능 시점/정책은 미정이므로 확인 필요 |
| PUT `/recruitments/{recruitmentId}/meeting-place` | `meetingPlace` 필수이되 nullable, `expectedVersion` 필수 | `{ "meetingPlace", "version", "notificationState" }` | 작성자. null은 미정 전환. 현재 버전이 다르면 409. 현재 확정 참여자에게 변경 사실만 알림; `notificationState`는 저장과 별도 결과, 발송 수락≠수신. 버전·알림 저장은 현재 엔티티에 없어 보완 필요 |
| POST `/recruitments/{recruitmentId}/reopen` | 없음 | `{ "status" }` | 작성자 수동 재개. 시작 시각·정원·차단 등 자격 재검사; 종료 신청 자동 복원 안 함 |
| POST `/recruitments/{recruitmentId}/cancellation` | `reason` 선택 nullable 최대 1000 | `{ "status": "CANCELLED" }` | 작성자, 시작 전 확인 후 전체 취소. 확정 참여자만 사유 열람; 대기자는 사유 없는 종료만. 관련 대기·약속·채팅 권한·알림을 함께 처리 |

조건의 날짜·시각·음식은 위 PATCH에 포함하지 않고 §8의 조건 변경 흐름으로 통일한다. 확정 참여자가 없을 때 즉시 적용할 수 있는 경로와 있을 때 전원 동의를 구분한다. 장소는 동의 없이 별도 변경한다(DEC-223/224/247). 버전 불일치 시 앱이 사용자의 입력과 최신 장소를 함께 비교할 수 있어야 한다. 실제 버전 컬럼 및 알림 내구성은 미설계다.

### 신청

| 메서드·경로 | 요청 | 성공 data | 권한·주요 규칙 |
|---|---|---|---|
| POST `/recruitments/{recruitmentId}/applications` | `note` 선택 nullable 최대 1000, `revisionId` 필수 | `{ "applicationId", "status": "PENDING", "confirmedRevisionId" }` | 본인. 모집 열림·시작 전·정원·차단·기존 신청/거절 검증. `revisionId`가 최신이 아니면 재조회 요청. 신청 시 다른 확정 약속 충돌은 막지 않음 |
| GET `/me/applications` | `cursor`, `limit` 선택 | 신청 목록 `applicationId`, `status`, `recruitment` 요약, `needsReconfirmation` | 본인만. 차단 종료 시 DEC-245의 종료 당시 예정 시간과 상태만 반환; 원문·제목·음식·작성자·장소 미반환. 현재 엔티티에 해당 종료 스냅샷 없음 |
| GET `/me/applications/{applicationId}` | 없음 | 본인 신청의 상태, `initialTerms`, `currentTerms`, `needsReconfirmation` | 접근 자격을 재검사. 공식 장소 미포함. 신청 당시와 현재 조건 비교용 최초 버전은 현재 엔티티에 없어 보완 필요 |
| POST `/me/applications/{applicationId}/reconfirmation` | `revisionId` 필수 | `{ "applicationId", "confirmedRevisionId", "needsReconfirmation": false }` | 본인 대기 신청; 제출한 revision이 최신일 때만 유지. 확인 후 새 조건 변경 시 다시 확인 필요. 별도 모집자 알림 없음 |
| POST `/me/applications/{applicationId}/cancellation` | 없음 | `{ "applicationId", "status": "CANCELLED" }` | 본인의 대기 신청만. 조건 충족 시 새 신청 가능; 개별 거절 제한 유지 |
| GET `/recruitments/{recruitmentId}/applications` | `cursor`, `limit` 선택 | `items: [{ applicationId, applicant: ProfileSummary, note, status, needsReconfirmation }]`, `nextCursor` | 작성자만. 다른 신청자·확정 참여자에게 대기자 목록을 노출하지 않음 |
| POST `/recruitments/{recruitmentId}/applications/{applicationId}/approval` | 없음; 멱등 키 | `{ "applicationId", "status": "APPROVED", "appointmentId" }` | 작성자. 소속·대기·최신 조건·변경 제안 부재·정원·시간·차단·제한을 원자 검사. 마지막 자리 처리 시 다른 대기 신청 종료 |
| POST `/recruitments/{recruitmentId}/applications/{applicationId}/rejection` | 없음; 멱등 키 | `{ "applicationId", "status": "REJECTED" }` | 작성자. 개별 거절 후 재신청 제한 DEC-074. 상태 경합 시 최신 결과 확인 |

모집자의 확정 약속과 신청자 약속의 시간 충돌은 승인 시 검사한다. 같은 그룹의 기존 약속 자체는 제외한다. 상대의 충돌 사실이나 사유는 공개하지 않는다. 재확인·승인 경합, 두 마지막 자리 승인, 시작 시각 만료와 승인은 하나의 일관된 잠금 규칙 아래 재검사해야 한다.

## 7. 직접 식사 제안

| 메서드·경로 | 요청 | 성공 data | 권한·주요 규칙 |
|---|---|---|---|
| POST `/offers` | `recipientMemberId`, `mealTerms`, `areaId`, `meetingPlace` 필수 | `{ "offerId", "status": "PENDING" }` | 자기 자신 불가. 프로필 접근·상대의 노출/활동 자격·차단·제한 확인. 수신자는 수락 전 장소 확인 가능. 같은 방향 대기 중복 및 받은 대기 제안 처리 전 반대 제안 금지 |
| GET `/offers` | `direction=sent|received` 필수, `cursor`, `limit` | `items: [{ offerId, counterparty: ProfileSummary, mealTerms, area, status }]`, `nextCursor` | 본인이 보낸/받은 제안만. 만남 지점의 목록 노출 여부는 UI 정책 확인 후 결정 |
| GET `/offers/{offerId}` | 없음 | `{ offerId, sender, recipient, mealTerms, area, meetingPlace, status, processedAt }` | 발신자·수신자만. 처리 시각 nullable; 접근 제한 및 차단 시 표시 범위 별도 확인 |
| POST `/offers/{offerId}/acceptance` | 없음; 멱등 키 | `{ "offerId", "status": "ACCEPTED", "appointmentId" }` | 수신자만. 시작 전 대기·양측 상태·차단·확정 일정 충돌 검사 후 약속과 참여 생성. 수락과 취소 중 먼저 반영된 결과 유지 |
| POST `/offers/{offerId}/rejection` | 없음; 멱등 키 | `{ "offerId", "status": "REJECTED" }` | 수신자만, 사유 입력 없음. 거절 시각부터 원 발신자는 같은 수신자에게 3일 대기; 거절한 사람의 역방향은 즉시 가능(DEC-062/063) |
| POST `/offers/{offerId}/cancellation` | 없음; 멱등 키 | `{ "offerId", "status": "CANCELLED" }` | 발신자만, 미응답 상태. 수락·만료와 경합 시 상태 재확인 |

시작 시각까지 미응답이면 자동 만료한다. 자동 만료는 외부 호출 API가 아니라 내부 작업이며, 실행 지연이 있더라도 수락 시 현재 시각을 다시 검사한다. 상대의 일정 충돌 사유는 숨긴다.

## 8. 약속과 조건 변경

### 확정 약속

| 메서드·경로 | 요청 | 성공 data | 권한·주요 규칙 |
|---|---|---|---|
| GET `/me/appointments` | `cursor`, `limit` | `items: [{ appointmentId, mealTerms, status, sourceType }]`, `nextCursor` | 본인의 약속만. 예정/과거 필터와 정렬 정책 미정 |
| GET `/appointments/{appointmentId}` | 없음 | `{ appointmentId, mealTerms, status, participants, meetingPlace, sourceType }` | 현재 확정 참여자·작성자만 최신 장소 접근. 취소자의 정보 범위는 별도 권한 판단; 다른 사람의 충돌 일정과 미승인 신청자 미포함 |
| POST `/appointments/{appointmentId}/participation-cancellation` | 없음; 멱등 키 | `{ "appointmentId", "participationStatus": "CANCELLED" }` | 일반 참여자. 그룹은 본인 참여만 종료하고 나머지 유지; 1:1은 전체 약속 취소. 그룹 전체 취소는 모집 작성자 API. 시작 이후 취소는 미정 |

취소 이후 새 채팅과 새 장소에 접근할 수 없으며, 기존 대화는 허용된 시점까지만 읽는다. 재참여자의 이전 채팅 범위는 미정이다. 시간 충돌 조회는 자신에게만 제공하며, 필요하다면 `GET /me/appointments/conflicts?startAt=...&endAt=...`를 제안한다. 이 조회는 검증 보조일 뿐 확정 시 서버의 원자적 재검사를 대신하지 않는다.

### 모집 조건 변경

`MealTerms`의 시작·종료·음식이 대상이다. 현재 조건과 제안 조건을 분리해 표시하고, 적용 전까지 기존 약속은 유지한다. 제안/응답/철회 처리의 동시성과 멱등성은 필수다(DEC-224~236/265).

| 메서드·경로 | 요청 | 성공 data | 권한·주요 규칙 |
|---|---|---|---|
| POST `/recruitments/{recruitmentId}/term-changes` | `baseRevisionId`, `proposedTerms` 필수; 이른 기준 시각이 지난 예외의 `responseDeadlineAt` 선택 | `{ "changeId", "state", "baseTerms", "proposedTerms", "deadlineAt" }` | 작성자. 현재 조건과 base 일치 검사. 확정 참여자가 없으면 유효성 확인 후 즉시 적용, 있으면 응답 대상 고정·신규 승인 중단. 상태는 API 제안 `APPLIED` 또는 `PENDING` |
| GET `/recruitments/{recruitmentId}/term-changes/{changeId}` | 없음 | `{ changeId, state, baseTerms, proposedTerms, deadlineAt, myResponse }` | 작성자·대상 참여자만. 다른 참가자의 충돌 상세 비공개. myResponse nullable |
| POST `/recruitments/{recruitmentId}/term-changes/{changeId}/responses` | `decision` 필수 `AGREE` 또는 `REJECT` | `{ "changeId", "myResponse", "state" }` | 제안 당시 대상인 현재 참여자. 거절자는 참여 취소; 남은 참여자 전원 동의 및 충돌 재검사 후 적용. 기한 경과·철회 경합 검사 |
| POST `/recruitments/{recruitmentId}/term-changes/{changeId}/withdrawal` | 없음; 멱등 키 | `{ "changeId", "state": "WITHDRAWN" }` | 작성자. 이미 취소된 참여 복원하지 않고 기존 조건 유지. 다른 자격 충족 시 승인 재개 |

응답 기한·미응답 취소는 DEC-226/228/229의 기존·제안 시작 시각과 별도 기한 규칙을 따른다. **전원 미응답은 미응답 참여를 취소하고 제안 종료**하며, 일부 동의 상황과 시간 충돌 잔존 시 DEC-265에 따라 별도 처리한다. 기한·응답·참여 집합·결과 및 신청 당시 revision 보존은 현 엔티티만으로 충분히 보장되지 않으므로 보완이 필요하다. 변경·결과·미응답 사전 알림은 앱 상태와 별도로 내구성 있게 처리해야 한다.

## 9. 약속 채팅

| 메서드·경로 | 요청 | 성공 data | 권한·주요 규칙 |
|---|---|---|---|
| GET `/appointments/{appointmentId}/messages` | `cursor`, `limit` 선택 | `items: [{ messageId, sender: ProfileSummary, body, createdAt }]`, `nextCursor` | 해당 약속의 허용된 참여 이력만. 취소자는 취소 전 메시지만. 신규/재참여자의 이전 메시지 허용 범위 미정 |
| POST `/appointments/{appointmentId}/messages` | `body` 필수 문자열; 최대 길이 미정, `Idempotency-Key` 제안 | `{ "messageId", "createdAt" }` | 현재 발송 권한을 확인하고 저장. 취소·제한·1:1 차단과 경쟁 시 권한 및 메시지 순서를 원자적으로 처리. 확정 전 채팅 없음 |

실시간 전달은 프로젝트에 WebSocket 의존성이 있으나 프로토콜·인증·재접속·중복·순서가 미정이다. 위 REST 저장·조회는 제안이며 WebSocket 사용을 확정하거나 전달 보장을 주장하지 않는다. 그룹 내 차단 예외 DEC-105와 1:1 전송 제한 DEC-076/082/083을 구분한다. 메시지 수정·삭제·첨부·읽음은 미정이다.

## 10. 대표 요청·응답

모집 게시 예시(`POST /api/v1/recruitments`, 멱등 키 포함):

```json
{
  "title": "점심 함께해요",
  "mealTerms": {
    "startAt": "2026-12-20T03:00:00Z",
    "endAt": "2026-12-20T04:00:00Z",
    "food": "한식"
  },
  "areaId": "12",
  "capacity": 3,
  "description": null,
  "meetingPlace": null
}
```

201 응답 예시:

```json
{
  "success": true,
  "code": "",
  "message": "요청에 성공했습니다.",
  "data": { "recruitmentId": "101", "status": "OPEN", "revisionId": "201" }
}
```

참여 확정 이후 모집 조건 변경을 제안하는 요청 예시(`POST /api/v1/recruitments/101/term-changes`):

```json
{
  "baseRevisionId": "201",
  "proposedTerms": {
    "startAt": "2026-12-20T03:30:00Z",
    "endAt": "2026-12-20T04:30:00Z",
    "food": "한식"
  }
}
```

`responseDeadlineAt`은 이른 기준 시각이 이미 지난 예외일 때만 정책에 맞춰 요구한다. 참가자 응답과 적용 전까지 현재 약속 조건은 유지한다.

## 11. 구현 전 확인과 검증

1. **인증과 권한:** 인증 수단·가입·탈퇴, 사진 저장과 공개 경로, 차단·제한 조회/운영, 그룹 예외를 먼저 결정하고 엔티티·서비스에 반영한다. 본인 식별은 서버 컨텍스트에서 수행한다.
2. **현재 모델 공백:** 멱등 작업·장소 버전·신청 최초 조건·차단 종료 스냅샷·알림/발송 이력, 주 지역 상위 행정구역과 인접 자료는 현재 엔티티에 없다. 확정 약속 생성 시점과 대기/확정 구분도 DB 리뷰 C1 해결이 선행되어야 한다.
3. **트랜잭션:** 동일 사용자 교차 확정, 마지막 자리 동시 승인, 수락 대 취소/만료, 변경 대상 집합 대 승인, 장소 동시 수정, 메시지 대 취소를 실제 DB에서 병렬 검증한다. 현재 JPA 관계·CHECK만으로 교차 행 규칙이 보장되지 않는다.
4. **알림:** 장소 변경 알림은 최신 변경 기준, 기존 수신 자격 재확인, 실패 시 1/5/10분 재시도와 불명확 시 중복 발송 보류를 따른다(DEC-249~254). 저장 성공·발송 수락·수신/열람을 구별한다. 채널·토큰·운영자 접근·보존은 미정이다.
5. **보안·개인정보:** 미승인 장소와 취소 사유, 타인 일정, 대기 신청자·채팅, 차단 여부가 직접 URL·목록·오류·로그로 유출되지 않는지 검증한다. 정확 좌표는 위치 확인 후 저장하지 않는다. 모든 조회와 실시간 전달에서 권한을 재검사한다.
6. **계약 미결:** 위치 검증 및 임시 탐색, 목록 필터와 시작 후 노출·정렬, 사진 업로드, 요청 길이·페이지 크기, 채팅 저장·읽음·재참여 범위, 장소 변경의 `notificationState` 값과 운영 처리. 합의 전 위 세부안은 제안이다.
7. **구현 순서 제안:** 공통 인증·권한·오류·멱등 기반과 모델 보완 → 지역·프로필 → 모집·신청 → 직접 제안·약속 → 조건 변경·알림 → 채팅. 실제 우선순위와 기존 차단/신고 범위는 오너 확인이 필요하다. 계약 테스트와 MySQL 통합 테스트를 구현 단계에서 수행한다.

이 문서는 정적 설계 검토 결과이며 HTTP 호출·DB 변경·API 구현·인수 테스트는 수행하지 않았다.
