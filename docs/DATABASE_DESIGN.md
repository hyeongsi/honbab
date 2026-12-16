# 데이터베이스 설계 검토 초안

> DB-001 · 0.3.5 · Draft · 작성/수정 2026-12-13
> 작성: Codex · 담당/검토: 프로젝트 오너 · 목적: 기능 설계의 데이터 구조 검토. 구현 승인 아님.

## 명명 규칙과 공통 물리 명세

**표를 읽는 순서:** 아래의 테이블 도메인 → 컬럼 접미사 → 공통 컬럼을 확인한 뒤 각 테이블 상세를 읽는다. 명명은 제안이며 설계 승인 전이다.

**테이블:** 테이블은 대문자 `TB_<도메인>_<업무명>` 형식으로 작성한다. 도메인 접두사는 `MBR` 회원, `GEO` 지역, `RCT` 모집, `MCH` 직접 매칭, `APM` 약속, `CHT` 채팅이다. DB 스키마 분리를 뜻하지 않는다. JPA는 물리 명명 전략에 의해 소문자로 바뀌지 않도록 테이블 식별자를 명시적으로 인용한다. MySQL의 `lower_case_table_names`와 운영체제에 따라 실제 저장·비교 방식이 달라지므로 배포 환경에서 검증한다. 기존 소문자 테이블의 자동 이름 변경이나 데이터 이전은 수행하지 않는다.

**컬럼:** 대문자 영문 단어를 밑줄로 연결하고 마지막에 의미를 나타내는 접미사를 붙인다. 예: `MEAL_START_DTM`은 식사 시작 일시, `PARTICIPANT_CAPACITY_CNT`는 작성자를 포함한 총정원이다. 업무 단어는 가능한 한 줄이지 않고, 접미사만 아래의 공통 약어를 사용한다.

| 접미사 | 의미 | 기본 타입 예시 |
|---|---|---|
| `_ID` | 업무 식별자 | BIGINT UNSIGNED; 감사 행위자는 아래 예외 |
| `_NM` | 이름·제목 | VARCHAR |
| `_CD` | 코드·상태 | VARCHAR |
| `_CN` | 내용·설명 | VARCHAR 또는 TEXT |
| `_VAL` | 값·참조 | VARCHAR |
| `_YN` | 참/거짓 | BOOLEAN, CHECK IN (0,1) |
| `_CNT` / `_NO` | 개수 / 순번 | 정수 |
| `_DTM` | 날짜와 시각 | DATETIME(6) |

**컬럼 접미사 읽기:** 접미사는 의미와 타입 가이드이며 길이·NULL·제약의 개별 명세를 대신하지 않는다. 업무 FK는 참조 PK와 같은 의미의 식별자를 쓰되 역할을 구분할 때 `AUTHOR_MEMBER_ID`처럼 역할을 붙인다. 각 업무 PK는 BIGINT UNSIGNED NOT NULL AUTO_INCREMENT다. 아래 네 컬럼은 **모든 테이블**에 적용한다.

### 모든 테이블의 공통 컬럼

| 컬럼 | 설명 | 타입 | NULL | 기본값·정책 |
|---|---|---|---|---|
| CREATED_BY_ID | 생성 행위자 | VARCHAR(100) | ! | 기본값 없음; 서버가 설정 |
| CREATED_AT_DTM | 생성 일시 | DATETIME(6) | ! | DEFAULT CURRENT_TIMESTAMP(6) |
| UPDATED_BY_ID | 최종 수정 행위자 | VARCHAR(100) | ! | 기본값 없음; 생성 시 생성자와 같음 |
| UPDATED_AT_DTM | 최종 수정 일시 | DATETIME(6) | ! | DEFAULT CURRENT_TIMESTAMP(6); 생성 시 생성 일시와 같음 |

행위자는 회원과 배치·시스템을 포함하므로 `member:<회원 ID>`, `system:<작업명>` 형식의 서버 식별자를 제안하며 회원 FK는 강제하지 않는다. 형식과 개인정보 보존·익명화 정책은 미정이다. 인증된 요청에서 서버가 값을 결정하고 클라이언트 입력은 신뢰하지 않는다. 배치·초기 적재도 명시적인 시스템 식별자를 사용한다. 생성 시 네 값을 함께 기록하고 변경 시 수정자와 수정일을 같은 트랜잭션에서 갱신한다. UTC 세션과 직접 SQL 통제를 검증한다. 불변 이력도 생성 시 네 값을 채우며 내용의 수정 허용을 뜻하지 않는다. 최종 수정 정보는 전체 변경 이력이나 보안 감사 로그가 아니다.

### 상세 명세 읽는 법

표의 `!`는 NOT NULL, `?`는 NULL 허용, `—`는 기본값 없음이다. FK는 별도 표기가 없으면 ON DELETE RESTRICT ON UPDATE RESTRICT. 별도 지정하지 않은 nullable 필드의 기본값은 NULL이다. 상태 CHECK는 값만 보장하고 전이는 트랜잭션에서 검증한다. 길이는 검토용 가정이다.

## 분석과 범위

[README](../README.md)의 FR-CORE-01~07과 [결정 기록](DECISIONS.md)을 기준으로 모집·직접 제안·확정 약속, 지역 확인 및 모집 조건 변경을 우선 설계한다. 전체 MVP와 요구사항은 미승인이다. 차단·신고·운영 제한 및 알림의 기존 결정도 존재하나 이 초안에서 상세 물리 설계하지 못했다. 따라서 전체 기능을 구현하기 위한 완성 명세가 아니다. 관련 공백을 아래에 명시한다.

프로젝트는 Java 21, Spring Boot, Spring Data JPA, MySQL 드라이버 및 H2 런타임 의존성을 사용한다. 실제 DB 접속 설정은 외부 properties를 참조하므로 종류·버전·운영 상태는 확인하지 못했다. 최초 분석 시 엔티티와 마이그레이션을 발견하지 못했으며 이후 12개 JPA 엔티티를 작성했다. 현재 마이그레이션은 없다. 프런트는 Expo/React Native이고 `design/`은 가상 데이터다. 기존 DB 명명 규칙은 발견되지 않았다. 앞서 정리한 규칙은 오너 요청에 따른 제안이며 구현 전이다.

**물리 설계 가정:** MySQL 8.0.16 이상, InnoDB, utf8mb4, UTC DATETIME(6), 숫자 대리키. 실제 버전의 CHECK 강제 여부를 검증한다. 타입 길이와 상태명은 제안이며 정책 결정이 아니다. H2 검증만으로 MySQL 동작을 보장할 수 없다.

## 백엔드 도메인 패키지

새 패키지를 만들 때는 먼저 기존 도메인별 구조를 확인하고 같은 역할의 코드는 동일한 위치와 명명 방식을 따른다. 공통 파일 기능도 `common.file.domain.entity`처럼 기존 도메인 아래의 `domain.entity` 구조를 적용한다. 아직 다른 도메인에 선례가 없는 컨트롤러·서비스·저장소 패키지의 공통 표준은 확정하지 않았으며, 다른 구조를 추가하기 전 기존 코드를 확인한다. 각 도메인의 JPA 엔티티는 `<도메인>.domain.entity`에 둔다. 예를 들어 회원 엔티티는 `member.domain.entity.Member`이다. 엔티티가 아닌 도메인 객체는 해당 `<도메인>.domain`에 두며, `@MappedSuperclass`인 공통 `AuditableEntity`는 `common.domain`에 유지한다. 패키지 변경은 DB 테이블이나 컬럼 변경을 뜻하지 않는다.

## 테이블과 기능 매핑

| 테이블 | 책임 및 근거 |
|---|---|
| TB_MBR_MEMBER | 프로필·사람 찾기 설정, FR-CORE-05 |
| TB_GEO_AREA, TB_MBR_AREA | 읍면동과 등록·주 지역 확인, DEC-197~204/271 |
| TB_RCT_RECRUITMENT, TB_RCT_REVISION | 모집과 적용된 조건의 버전, FR-CORE-01/02, DEC-215/218~220 |
| TB_RCT_APPLICATION | 모집 신청과 조건 확인, FR-CORE-03/04 |
| TB_MCH_OFFER | 개인 간 식사 제안, FR-CORE-05/06 |
| TB_APM_APPOINTMENT, TB_APM_MEMBER | 확정 조건·참여 및 취소, FR-CORE-07, DEC-035/036/264 |
| TB_RCT_CHANGE_PROPOSAL, TB_RCT_CHANGE_RESPONSE | 모집 조건 변경 제안·대상별 응답, DEC-224~231/265 |
| TB_CHT_MESSAGE | 약속 대화, FR-CORE-07 |

홈은 TB_RCT_RECRUITMENT/TB_RCT_REVISION/TB_GEO_AREA, 신청 승인은 TB_RCT_RECRUITMENT/TB_RCT_APPLICATION/TB_APM_APPOINTMENT/TB_APM_MEMBER, 직접 제안 수락은 TB_MCH_OFFER/TB_APM_APPOINTMENT/TB_APM_MEMBER, 약속 채팅은 TB_APM_APPOINTMENT/TB_APM_MEMBER/TB_CHT_MESSAGE를 사용한다. 조건 변경은 TB_RCT_REVISION/TB_RCT_CHANGE_PROPOSAL/TB_RCT_CHANGE_RESPONSE/TB_RCT_APPLICATION 및 약속을 함께 사용한다.

## 테이블별 상세 명세

### TB_MBR_MEMBER — 이용자 프로필

| 컬럼 | 설명 | 타입 | NULL | 제약/기본값 |
|---|---|---|---|---|
| MEMBER_ID | 행 식별자 | BIGINT UNSIGNED | ! | PK, AUTO_INCREMENT |
| CREATED_BY_ID, CREATED_AT_DTM, UPDATED_BY_ID, UPDATED_AT_DTM | 공통 감사 항목 | 공통 명세 참조 | ! | 공통 명세 참조 |
| NICKNAME_NM | 닉네임 | VARCHAR(50) | ! | — |
| INTRODUCTION_CN | 소개 | VARCHAR(1000) | ? | NULL |
| PROFILE_PHOTO_REFERENCE_VAL | 사진 참조 | VARCHAR(512) | ? | NULL |
| DISCOVERY_ENABLED_YN | 노출 설정 | BOOLEAN | ! | FALSE; CHECK IN (0,1) |

인덱스 `(DISCOVERY_ENABLED_YN,MEMBER_ID)`는 후보 조회용이다. 사진 수·닉네임 중복·계정 인증은 미정이다.

### TB_GEO_AREA — 행정 동네

| 컬럼 | 설명 | 타입 | NULL | 제약/기본값 |
|---|---|---|---|---|
| AREA_ID | 행 식별자 | BIGINT UNSIGNED | ! | PK, AUTO_INCREMENT |
| CREATED_BY_ID, CREATED_AT_DTM, UPDATED_BY_ID, UPDATED_AT_DTM | 공통 감사 항목 | 공통 명세 참조 | ! | 공통 명세 참조 |
| EXTERNAL_AREA_CD | 행정구역 코드 | VARCHAR(32) | ! | UNIQUE |
| AREA_NM | 명칭 | VARCHAR(100) | ! | — |

코드 출처, 상위 행정구역, 인접 지역 데이터는 미정이다.

### TB_MBR_AREA — 등록 지역

| 컬럼 | 설명 | 타입 | NULL | 제약/기본값 |
|---|---|---|---|---|
| MEMBER_AREA_ID | 행 식별자 | BIGINT UNSIGNED | ! | PK, AUTO_INCREMENT |
| CREATED_BY_ID, CREATED_AT_DTM, UPDATED_BY_ID, UPDATED_AT_DTM | 공통 감사 항목 | 공통 명세 참조 | ! | 공통 명세 참조 |
| MEMBER_ID | 이용자 | BIGINT UNSIGNED | ! | FK TB_MBR_MEMBER.MEMBER_ID |
| AREA_ID | 동네 | BIGINT UNSIGNED | ! | FK TB_GEO_AREA.AREA_ID |
| PRIMARY_AREA_YN | 주 지역 | BOOLEAN | ! | FALSE; CHECK IN (0,1) |
| AREA_VERIFIED_AT_DTM | 마지막 확인 성공 | DATETIME(6) | ? | NULL |

UNIQUE `(MEMBER_ID,AREA_ID)`, 인덱스 `(AREA_ID)`. 이용자 행 잠금으로 최대 3개와 주 지역 최대 1개를 보장한다. 주 지역 확인 실패 시 기존 시각 유지, 마지막 성공부터 90일을 산정한다. 정확한 좌표는 저장하지 않는다.

### TB_RCT_RECRUITMENT — 모집

| 컬럼 | 설명 | 타입 | NULL | 제약/기본값 |
|---|---|---|---|---|
| RECRUITMENT_ID | 행 식별자 | BIGINT UNSIGNED | ! | PK, AUTO_INCREMENT |
| CREATED_BY_ID, CREATED_AT_DTM, UPDATED_BY_ID, UPDATED_AT_DTM | 공통 감사 항목 | 공통 명세 참조 | ! | 공통 명세 참조 |
| AUTHOR_MEMBER_ID | 작성자 | BIGINT UNSIGNED | ! | FK TB_MBR_MEMBER.MEMBER_ID |
| AREA_ID | 모집 동네 | BIGINT UNSIGNED | ! | FK TB_GEO_AREA.AREA_ID |
| RECRUITMENT_TITLE_NM | 제목 | VARCHAR(200) | ! | — |
| RECRUITMENT_DESCRIPTION_CN | 설명 | TEXT | ? | NULL |
| MEETING_PLACE_CN | 만남 장소 | VARCHAR(500) | ? | NULL |
| PARTICIPANT_CAPACITY_CNT | 작성자 포함 총원 | TINYINT UNSIGNED | ! | CHECK BETWEEN 2 AND 4 |
| RECRUITMENT_STATUS_CD | 상태 | VARCHAR(20) | ! | CHECK IN ('OPEN','CLOSED','CANCELLED') |
| CANCELLATION_REASON_CN | 전체 취소 사유 | VARCHAR(1000) | ? | NULL |

인덱스 `(AREA_ID,RECRUITMENT_STATUS_CD,RECRUITMENT_ID)`, `(AUTHOR_MEMBER_ID,RECRUITMENT_ID)`: 지역 목록과 작성자 관리. 현재 조건은 최신 revision을 읽는다. 장소는 승인 전 비공개, 취소 사유는 당시 확정 참여자에 한해 공개한다.

### TB_RCT_REVISION — 적용된 조건 이력

| 컬럼 | 설명 | 타입 | NULL | 제약/기본값 |
|---|---|---|---|---|
| REVISION_ID | 행 식별자 | BIGINT UNSIGNED | ! | PK, AUTO_INCREMENT |
| CREATED_BY_ID, CREATED_AT_DTM, UPDATED_BY_ID, UPDATED_AT_DTM | 공통 감사 항목 | 공통 명세 참조 | ! | 공통 명세 참조 |
| RECRUITMENT_ID | 모집 | BIGINT UNSIGNED | ! | FK TB_RCT_RECRUITMENT.RECRUITMENT_ID |
| REVISION_NO | 버전 번호 | INT UNSIGNED | ! | CHECK > 0 |
| MEAL_START_DTM, MEAL_END_DTM | 시작·종료 | DATETIME(6) | ! | CHECK MEAL_END_DTM > MEAL_START_DTM |
| FOOD_NM | 음식 | VARCHAR(200) | ! | — |

UNIQUE `(RECRUITMENT_ID,REVISION_NO)`. 모집 행 잠금으로 버전을 증가시키고 최대 번호를 현재 조건으로 읽는다. 조건 비교가 필요한 이력이다.

### TB_RCT_APPLICATION — 신청

| 컬럼 | 설명 | 타입 | NULL | 제약/기본값 |
|---|---|---|---|---|
| APPLICATION_ID | 행 식별자 | BIGINT UNSIGNED | ! | PK, AUTO_INCREMENT |
| CREATED_BY_ID, CREATED_AT_DTM, UPDATED_BY_ID, UPDATED_AT_DTM | 공통 감사 항목 | 공통 명세 참조 | ! | 공통 명세 참조 |
| RECRUITMENT_ID | 모집 | BIGINT UNSIGNED | ! | FK TB_RCT_RECRUITMENT.RECRUITMENT_ID |
| APPLICANT_MEMBER_ID | 신청자 | BIGINT UNSIGNED | ! | FK TB_MBR_MEMBER.MEMBER_ID |
| CONFIRMED_REVISION_ID | 마지막 확인 조건 | BIGINT UNSIGNED | ! | FK TB_RCT_REVISION.REVISION_ID |
| APPLICATION_NOTE_CN | 선택 메모 | VARCHAR(1000) | ? | NULL |
| APPLICATION_STATUS_CD | 상태 | VARCHAR(24) | ! | CHECK IN ('PENDING','APPROVED','REJECTED','CANCELLED','FULL','EXPIRED') |

인덱스 `(RECRUITMENT_ID,APPLICATION_STATUS_CD,CREATED_AT_DTM)`, `(APPLICANT_MEMBER_ID,APPLICATION_STATUS_CD)`, `(CONFIRMED_REVISION_ID)`: 관리·개인 목록 및 FK. 재신청 이력은 별도 행으로 남긴다. 동일 모집의 revision인지, 중복 대기와 개별 거절 후 신청 가능 여부를 트랜잭션에서 검증한다. 최신 조건 미확인 시 승인하지 않는다.

### TB_MCH_OFFER — 직접 제안

| 컬럼 | 설명 | 타입 | NULL | 제약/기본값 |
|---|---|---|---|---|
| OFFER_ID | 행 식별자 | BIGINT UNSIGNED | ! | PK, AUTO_INCREMENT |
| CREATED_BY_ID, CREATED_AT_DTM, UPDATED_BY_ID, UPDATED_AT_DTM | 공통 감사 항목 | 공통 명세 참조 | ! | 공통 명세 참조 |
| SENDER_MEMBER_ID, RECIPIENT_MEMBER_ID | 발신·수신자 | BIGINT UNSIGNED | ! | 각각 FK TB_MBR_MEMBER.MEMBER_ID; CHECK 서로 다름 |
| AREA_ID | 지역 | BIGINT UNSIGNED | ! | FK TB_GEO_AREA.AREA_ID |
| MEAL_START_DTM, MEAL_END_DTM | 시간 | DATETIME(6) | ! | CHECK MEAL_END_DTM > MEAL_START_DTM |
| FOOD_NM | 음식 | VARCHAR(200) | ! | — |
| MEETING_PLACE_CN | 만남 지점 | VARCHAR(500) | ! | — |
| OFFER_STATUS_CD | 상태 | VARCHAR(20) | ! | CHECK IN ('PENDING','ACCEPTED','REJECTED','CANCELLED','EXPIRED') |
| PROCESSED_AT_DTM | 처리 시각 | DATETIME(6) | ? | NULL |

인덱스 `(SENDER_MEMBER_ID,RECIPIENT_MEMBER_ID,OFFER_STATUS_CD)`, `(RECIPIENT_MEMBER_ID,OFFER_STATUS_CD,CREATED_AT_DTM)`, `(AREA_ID)`, `(OFFER_STATUS_CD,MEAL_START_DTM)`는 중복·받은 제안·FK·만료 조회용이다. 같은 방향의 대기 중복을 방지하고 거절 시각부터 발신자의 3일 대기, 역방향 즉시 허용을 검증한다. 수신자에게 장소는 수락 전 공개한다.

### TB_APM_APPOINTMENT — 확정 약속

| 컬럼 | 설명 | 타입 | NULL | 제약/기본값 |
|---|---|---|---|---|
| APPOINTMENT_ID | 행 식별자 | BIGINT UNSIGNED | ! | PK, AUTO_INCREMENT |
| CREATED_BY_ID, CREATED_AT_DTM, UPDATED_BY_ID, UPDATED_AT_DTM | 공통 감사 항목 | 공통 명세 참조 | ! | 공통 명세 참조 |
| RECRUITMENT_ID | 모집 원본 | BIGINT UNSIGNED | ? | FK TB_RCT_RECRUITMENT.RECRUITMENT_ID; UNIQUE |
| OFFER_ID | 제안 원본 | BIGINT UNSIGNED | ? | FK TB_MCH_OFFER.OFFER_ID; UNIQUE |
| MEAL_START_DTM, MEAL_END_DTM | 현재 시간 | DATETIME(6) | ! | CHECK MEAL_END_DTM > MEAL_START_DTM |
| FOOD_NM | 현재 음식 | VARCHAR(200) | ! | — |
| APPOINTMENT_STATUS_CD | 상태 | VARCHAR(20) | ! | CHECK IN ('CONFIRMED','CANCELLED') |

CHECK 정확히 한 원본만 존재: `(RECRUITMENT_ID IS NULL) <> (OFFER_ID IS NULL)`. MySQL UNIQUE는 NULL 여러 개를 허용한다. 모집 작성 때 작성자 약속을 만들고 제안은 수락 시 생성한다는 가정이다. 현재 조건 복제는 공통 충돌 조회를 위한 의도적 비정규화이며 원본 변경과 같은 트랜잭션으로 일치시킨다.

### TB_APM_MEMBER — 참여 이력

| 컬럼 | 설명 | 타입 | NULL | 제약/기본값 |
|---|---|---|---|---|
| APPOINTMENT_MEMBER_ID | 행 식별자 | BIGINT UNSIGNED | ! | PK, AUTO_INCREMENT |
| CREATED_BY_ID, CREATED_AT_DTM, UPDATED_BY_ID, UPDATED_AT_DTM | 공통 감사 항목 | 공통 명세 참조 | ! | 공통 명세 참조 |
| APPOINTMENT_ID | 약속 | BIGINT UNSIGNED | ! | FK TB_APM_APPOINTMENT.APPOINTMENT_ID |
| MEMBER_ID | 참여자 | BIGINT UNSIGNED | ! | FK TB_MBR_MEMBER.MEMBER_ID |
| JOINED_AT_DTM | 확정 시각 | DATETIME(6) | ! | — |
| LEFT_AT_DTM | 취소 시각 | DATETIME(6) | ? | CHECK LEFT_AT_DTM IS NULL OR LEFT_AT_DTM >= JOINED_AT_DTM |
| REPORT_BASIS_MEAL_START_DTM | 취소 당시 신고 기준 시간 | DATETIME(6) | ? | NULL |

인덱스 `(APPOINTMENT_ID,LEFT_AT_DTM)`, `(MEMBER_ID,LEFT_AT_DTM,APPOINTMENT_ID)`는 정원과 개인 일정 조회용이다. 재참여를 위해 이력 행을 허용하되 활성 행은 잠금으로 하나만 유지한다. 신고 기준 시간은 DEC-138~143 근거이나 신고 구조는 미설계다.

### TB_RCT_CHANGE_PROPOSAL — 모집 조건 변경 제안

| 컬럼 | 설명 | 타입 | NULL | 제약/기본값 |
|---|---|---|---|---|
| PROPOSAL_ID | 행 식별자 | BIGINT UNSIGNED | ! | PK, AUTO_INCREMENT |
| CREATED_BY_ID, CREATED_AT_DTM, UPDATED_BY_ID, UPDATED_AT_DTM | 공통 감사 항목 | 공통 명세 참조 | ! | 공통 명세 참조 |
| RECRUITMENT_ID | 모집 | BIGINT UNSIGNED | ! | FK TB_RCT_RECRUITMENT.RECRUITMENT_ID |
| BASE_REVISION_ID | 기존 조건 | BIGINT UNSIGNED | ! | FK TB_RCT_REVISION.REVISION_ID |
| MEAL_START_DTM, MEAL_END_DTM | 제안 시간 | DATETIME(6) | ! | CHECK MEAL_END_DTM > MEAL_START_DTM |
| FOOD_NM | 제안 음식 | VARCHAR(200) | ! | — |
| RESPONSE_DEADLINE_DTM | 응답 마감 | DATETIME(6) | ! | — |
| PROPOSAL_STATUS_CD | 처리 상태 | VARCHAR(20) | ! | CHECK IN ('PENDING','APPLIED','WITHDRAWN','ENDED') |

인덱스 `(RECRUITMENT_ID,PROPOSAL_STATUS_CD)`, `(PROPOSAL_STATUS_CD,RESPONSE_DEADLINE_DTM)`, `(BASE_REVISION_ID)`는 진행 제안·만료·FK 조회용이다. 모집당 진행 제안 하나를 잠금으로 보장하는 제안이다. 기준 revision 소속 및 마감 산정은 서비스에서 검증한다. 장소 변경은 별도다.

### TB_RCT_CHANGE_RESPONSE — 참여자 변경 응답

| 컬럼 | 설명 | 타입 | NULL | 제약/기본값 |
|---|---|---|---|---|
| RESPONSE_ID | 행 식별자 | BIGINT UNSIGNED | ! | PK, AUTO_INCREMENT |
| CREATED_BY_ID, CREATED_AT_DTM, UPDATED_BY_ID, UPDATED_AT_DTM | 공통 감사 항목 | 공통 명세 참조 | ! | 공통 명세 참조 |
| PROPOSAL_ID | 제안 | BIGINT UNSIGNED | ! | FK TB_RCT_CHANGE_PROPOSAL.PROPOSAL_ID |
| APPOINTMENT_MEMBER_ID | 응답 대상 | BIGINT UNSIGNED | ! | FK TB_APM_MEMBER.APPOINTMENT_MEMBER_ID |
| RESPONSE_STATUS_CD | 응답 | VARCHAR(20) | ! | CHECK IN ('PENDING','AGREED','REJECTED','EXPIRED') |
| PROCESSED_AT_DTM | 응답·만료 시각 | DATETIME(6) | ? | NULL |

UNIQUE `(PROPOSAL_ID,APPOINTMENT_MEMBER_ID)`, 인덱스 `(APPOINTMENT_MEMBER_ID)`. 제안 당시 대상자를 고정하며 동일 모집의 참여자인지 검증한다.

### TB_CHT_MESSAGE — 약속 대화

| 컬럼 | 설명 | 타입 | NULL | 제약/기본값 |
|---|---|---|---|---|
| MESSAGE_ID | 행 식별자 | BIGINT UNSIGNED | ! | PK, AUTO_INCREMENT |
| CREATED_BY_ID, CREATED_AT_DTM, UPDATED_BY_ID, UPDATED_AT_DTM | 공통 감사 항목 | 공통 명세 참조 | ! | 공통 명세 참조 |
| APPOINTMENT_ID | 약속 | BIGINT UNSIGNED | ! | FK TB_APM_APPOINTMENT.APPOINTMENT_ID |
| SENDER_MEMBER_ID | 발신자 | BIGINT UNSIGNED | ! | FK TB_MBR_MEMBER.MEMBER_ID |
| MESSAGE_CN | 내용 | TEXT | ! | — |

인덱스 `(APPOINTMENT_ID,CREATED_AT_DTM,MESSAGE_ID)`, `(SENDER_MEMBER_ID)`는 대화 페이지와 FK용이다. 확정 전 채팅을 열지 않으며 취소자는 취소 전 대화만 읽는다. 동시 취소 경계는 시각만 비교하지 말고 약속 잠금과 순서가 보장되는 경계를 구현해야 한다.

## ERD

```mermaid
erDiagram
    TB_MBR_MEMBER ||--o{ TB_MBR_AREA : registers
    TB_GEO_AREA ||--o{ TB_MBR_AREA : contains
    TB_MBR_MEMBER ||--o{ TB_RCT_RECRUITMENT : authors
    TB_GEO_AREA ||--o{ TB_RCT_RECRUITMENT : locates
    TB_RCT_RECRUITMENT ||--|{ TB_RCT_REVISION : versions
    TB_RCT_RECRUITMENT ||--o{ TB_RCT_APPLICATION : receives
    TB_MBR_MEMBER ||--o{ TB_RCT_APPLICATION : submits
    TB_RCT_REVISION ||--o{ TB_RCT_APPLICATION : confirmed
    TB_MBR_MEMBER ||--o{ TB_MCH_OFFER : sends
    TB_MBR_MEMBER ||--o{ TB_MCH_OFFER : receives
    TB_GEO_AREA ||--o{ TB_MCH_OFFER : locates
    TB_RCT_RECRUITMENT o|--o| TB_APM_APPOINTMENT : source
    TB_MCH_OFFER o|--o| TB_APM_APPOINTMENT : source
    TB_APM_APPOINTMENT ||--|{ TB_APM_MEMBER : includes
    TB_MBR_MEMBER ||--o{ TB_APM_MEMBER : joins
    TB_RCT_RECRUITMENT ||--o{ TB_RCT_CHANGE_PROPOSAL : changes
    TB_RCT_REVISION ||--o{ TB_RCT_CHANGE_PROPOSAL : base
    TB_RCT_CHANGE_PROPOSAL ||--o{ TB_RCT_CHANGE_RESPONSE : collects
    TB_APM_MEMBER ||--o{ TB_RCT_CHANGE_RESPONSE : answers
    TB_APM_APPOINTMENT ||--o{ TB_CHT_MESSAGE : contains
    TB_MBR_MEMBER ||--o{ TB_CHT_MESSAGE : writes
```

두 선택 원본은 XOR다. 이용자와 지역, 약속과 이용자는 연결 테이블을 통한 N:M이며 모집과 약속, 제안과 약속은 각각 최대 1:1이다.

## 테이블·컬럼 코멘트

모든 테이블과 컬럼에는 용도를 설명하는 한국어 DB 코멘트를 작성한다. 기본키·외래키와 공통 생성/수정 컬럼도 포함한다. 엔티티 매핑에는 Hibernate `@Comment`를 사용하고 DB 설계서의 설명과 일치시킨다. 코멘트에는 개인정보나 실제 사용자 데이터를 넣지 않는다. 신규 스키마 생성 시 반영 결과를 확인하며, 기존 스키마에는 어노테이션 변경만으로 갱신된다고 가정하지 않고 마이그레이션을 별도로 검토한다.

## CHECK 제약 작성 규칙

독립적인 업무 규칙은 각각 별도의 이름 있는 CHECK 제약으로 정의한다. 서로 다른 검사를 하나의 AND 식으로 묶지 않는다. 예를 들어 약속 식사 시간 순서와 모집·제안 원본 중 정확히 하나만 존재해야 하는 규칙은 별개 제약이다. 하나의 규칙을 표현하기 위해 필요한 AND·OR는 같은 제약 안에 유지한다. 이름은 `ck_<대상>_<규칙>` 형식이며 테이블 간 충돌을 피한다. 컬럼·상태별 제약도 동일하게 독립적으로 관리하고 실제 DB의 생성 결과와 오류를 검증한다. 이미 생성된 제약은 엔티티 어노테이션만 수정해도 자동으로 교체된다고 가정하지 않으며, 기존 데이터 검증과 명시적인 마이그레이션이 필요하다.

## 무결성·수명 주기·선택 근거

- 승인·수락·시간 변경 시 관련 TB_MBR_MEMBER를 ID 순서로 잠그고 모집/제안·약속을 일관된 순서로 잠가 현재 상태·시각·정원·차단·시간 충돌을 재검사한다. 충돌식은 `기존 시작 < 새 종료 AND 새 시작 < 기존 종료`이며 같은 약속은 제외한다. 변경 적용 시 남은 모든 참여자를 검사한다. 잠금 순서와 데드락 재시도는 실제 DB에서 검증해야 한다.
- 정원에는 작성자를 포함하고 마지막 승인과 나머지 대기 종료를 원자적으로 처리한다. 취소 후 자동 재개하지 않는다. 수락과 취소, 동의와 철회는 잠금 후 상태 재확인으로 먼저 반영된 결과를 유지한다. 만료 작업은 조건을 재검사해 멱등 처리한다. 조건 변경 후 신청자의 확인 버전이 최신이 아니면 재확인한다.
- 조건부 중복과 시간 겹침은 단순 UNIQUE만으로 보장되지 않는다. 행 잠금은 단순하지만 모든 쓰기 경로의 일관성이 필요하다. 생성 열 기반 조건부 UNIQUE는 DB 강제력이 높지만 MySQL 의존성과 복잡도가 늘어 버전·정책 확인 후 비교한다.
- 공통 약속은 교차 시간 충돌·채팅을 단순하게 하지만 원본 조건과 동기화 비용이 있다. 원본별 약속은 중복이 적지만 교차 조회와 채팅이 복잡하다. 공통 약속을 추천하고 원자적 동기화를 검증한다. revision은 이전과 최신 조건 비교를 위해 현재값 덮어쓰기보다 적합하다.
- 신청·제안·참여·변경 응답 이력은 결과 확인과 재신청 규칙에 필요하지만 무기한 보관을 뜻하지 않는다. 탈퇴·익명화·보존 기간은 미정이다. RESTRICT는 우발적 연쇄 삭제를 막는 임시 제안이며 최종 삭제 정책이 아니다.
- 인덱스는 후보이며 실제 쿼리, EXPLAIN, 데이터 분포와 쓰기 비용 측정 후 보완한다. 지역·장소·소개·대화는 접근 최소화, 암호화, 로그 마스킹, 백업 삭제 정책이 필요하다. 현재 개발 설정의 SQL 바인딩 trace와 `ddl-auto: update`는 별도 검토 대상이다.

## 확인 필요 사항과 잠재적 문제

[독립 리뷰](DATABASE_DESIGN_REVIEW.md)는 DB-001 0.1.0의 기존 명칭 기준이다. 0.2.0과 0.3.0은 명명과 공통 감사 항목을 정리한 변경이며 리뷰 결함이 해결되었다는 뜻이 아니다. 게시와 확정 구분, 신청 최초 조건 보존, 동시성·권한·알림 등은 후속 검토가 필요하다.

1. 실제 DB 종류·버전, 시간대·문자 정렬, 행정구역 코드 출처와 인접 데이터, 음식·장소·제목의 길이와 표준화.
2. 계정 인증·탈퇴, 사진 수와 저장소, 개인정보 보유·삭제 정책. TB_MBR_MEMBER는 인증 설계가 아니다.
3. 차단 DEC-075~106, 신고와 운영 제한 DEC-107~190의 테이블·접근 제어·제한 자동 취소와 실패 복구는 미설계다. 차단·제한 검증 없이는 핵심 흐름도 안전하게 구현할 수 없다.
4. 장소·조건 변경과 취소의 알림, 전달 실패·재시도·운영 확인 DEC-238~254를 지원하는 내구성 있는 저장 구조가 없다. 알림 채널과 운영 요건 확인 후 작업 큐 또는 트랜잭션 아웃박스를 비교한다. 발송 성공은 수신이나 열람을 보장하지 않는다.
5. 채팅 보존·첨부·읽음, 신규/재참여자의 이전 대화 접근, 취소 경계와 시스템 이벤트 표현. 조건 변경 중 참여자 변동·응답 마감 계산, 직접 제안 확정 후 변경 및 식사 시작 후 취소.
6. 양방향 동시 제안, 재신청 제한, 결과 불명확 시 멱등키·결과 조회 및 운영 복구 정책. 지역·장소 변경 이력의 필요 범위.
7. 최대 지역 수·활성 신청/참여 중복, 정원, 시간 충돌, FK 간 소속 일치는 표의 CHECK/FK만으로 보장되지 않는다. 모든 쓰기 경로 통제와 MySQL 동시성 통합 테스트가 필요하다. DDL 실행·성능 검증은 수행하지 않았다.

정책 확인과 미설계 기능 보완 후 실제 DB에서 제약·잠금·마이그레이션을 검증하고 승인된 범위만 구현한다.

## 변경 이력

- 0.2.0 (2026-12-13): 오너 요청으로 도메인별 테이블명·컬럼 접미사와 전 테이블 생성/수정 행위자·일시를 제안. 기존 리뷰의 기능 설계 결함은 후속 검토로 유지.

- 0.3.0 (2026-12-13): 컬럼을 대문자로 통일하고 업무 의미를 드러내는 영어로 개선. 명명 규칙과 공통 컬럼을 문서 앞에 배치.

- 0.3.1 (2026-12-13): JPA 엔티티와 일반 도메인 객체의 패키지 배치를 기록.

- 0.3.2 (2026-12-13): 오너 요청으로 테이블명을 대문자로 통일하고 대소문자 및 기존 데이터 이전 검토 기준을 추가.

- 0.3.3 (2026-12-13): 독립적인 업무 규칙별 CHECK 분리 및 명명 원칙을 추가.

- 0.3.4 (2026-12-13): 테이블·컬럼 코멘트 작성 기준과 기존 스키마 반영 시 검토 사항을 추가.

- 0.3.5 (2026-12-13): 새 패키지는 기존 동일 역할의 도메인 구조와 명명 방식을 따르도록 명시.
