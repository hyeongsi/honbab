# Figma 상세 UI 설계 및 구현 매핑

> UX-FG-001 · 버전 0.7.0 · Draft · 작성 2026-12-12 / 수정 2026-12-13
> 작성: Codex · 담당/검토: 프로젝트 오너 · 목적: Figma 작업물과 구현·보완에 필요한 화면 명세를 연결

## 현재 산출물과 신뢰 범위

2026-12-13 공통 React Native 컴포넌트가 추가되었다. 구현 범위와 Figma 동기화 전 제한은 [디자인 시스템 구현 현황](DESIGN_SYSTEM.md#react-native-공통-컴포넌트-구현-현황--2026-12-13)을 따른다. 아래 과거 작업 기록의 ‘구현 전’ 표현은 해당 기록 당시의 상태다.

[Figma 파일 열기](https://www.figma.com/design/Q2dQuRbiXPRrdvweSE3T9c) · Figma MCP로 실제 파일을 만들고 편집했다. Starter 플랜의 3페이지 제한으로 `Foundations`, `Components`(도메인 컴포넌트 포함), `Screens & States`로 구성했다. [UI 분석](UI_DESIGN_ANALYSIS.md), [디자인 시스템](DESIGN_SYSTEM.md), [토큰 단일 기준](https://github.com/hyeongsi/honbab-frontend/blob/main/src/common/theme/tokens.ts)을 따른다. 원본은 [참조 이미지](../design/references/ui-2026-12-12/original.png)다. 파일의 화면은 **상세 설계의 초기 구조 초안**으로, 아래 미완성 항목을 보완하기 전에는 최종 구현 승인본이 아니다. Figma의 글자·그림과 화면 문구는 샘플이며 신규 기능·정책 확정이 아니다.

STEP 03-1에서 기존 파일을 수정했다. 원본 `tokens.ts`의 187개 항목과 Figma의 이름·종류·값·alias를 비교했고 Figma의 32비트 부동소수 표현 오차 두 건을 제외한 불일치는 없었다(`0.45` → `0.449999988`, `0.08` → `0.079999998`). 동일 컬렉션 안에서 이름 중복은 없다. 같은 값이 여러 이름에 나타나는 것은 primitive → semantic → component의 역할별 alias 또는 서로 다른 책임의 값이므로 임의로 통합하지 않았다. 전체 제품 정책과 디자인은 계속 Draft다.

컴포넌트·화면의 색상, 주요 padding·gap·radius·크기 및 텍스트 스타일을 실제 변수에 연결했다. 9개 텍스트 스타일의 크기·행간·자간은 변수에 연결된다. 캔버스의 Noto Sans KR은 시스템 글꼴을 흉내 내는 대체 글꼴이며 `bodyStrong`의 600은 Bold 700으로 대체되어 정확히 같지 않다. 시스템 폰트가 앱 기준이다. 디자인 전용 `bodySmall`(14/20 Regular), `sectionSmall`(18/26 Bold)은 기존 primitive에 연결한 보조 스타일이며 semantic 토큰 파일에 새 항목을 추가하지 않았다.

**남은 한계:** 모든 속성이 바인딩된 것은 아니며, 아래 토큰 사용 감사의 미사용 항목을 확인한다. 아이콘의 실제 패키지 설치·자산 검증은 구현 단계에서 필요하며, Figma의 Simple Design System 아이콘은 디자인 참고 인스턴스다. 음식·인물은 AI 생성 검수용 예시이며 실제 서비스 자산은 아니다. 화면별 상세 상태·프로토타입 동작·태블릿/회전·기기 접근성은 미검증이다. Toggle·Input 등의 컴포넌트는 스타일 구조이며 실제 동작은 구현 전이다. Figma와 코드 자동 동기화·Code Connect는 없으며 React 화면 구현도 진행하지 않았다.

## UI-REFINEMENT-01-A: Figma 작업 재개 계획

이번 단계에서는 Figma MCP 호출·Figma 수정·새 스크린샷을 수행하지 않았다. [공통 규격 비교와 흰 버튼 글자 제안](DESIGN_SYSTEM.md#ui-refinement-01-a-제안-흰색-버튼-글자와-공통-규격)을 다음 작업의 입력으로 사용한다. 현재 저장된 [홈](../design/references/ui-2026-12-13/home.png)·[모집](../design/references/ui-2026-12-13/recruitment.png)·[매칭](../design/references/ui-2026-12-13/matching.png)·[채팅](../design/references/ui-2026-12-13/chat.png)·[마이](../design/references/ui-2026-12-13/my.png) 캡처는 색상·타이포그래피 보정 전 상태다. 직전 작업에서 색상과 관리 카드 배경은 반영 후 확인했으나 타이포그래피 변경 후 캡처 및 오버플로는 미검증이다. 따라서 이미지와 최신 Figma가 동일하다고 전제하지 않는다.

| 우선 | 범위 | 묶음 수정 대상 / 확인할 영향 |
|---|---|---|
| P0 | 공통 색·타입 | 기존 변수와 alias의 실제 참조를 먼저 확인. 주요 Button의 흰색 20/28 700과 상태별 전경·배경을 용도별로 적용하는 방안을 검토. 공용 `onPrimary` 변경이 Chip·Tabs·아이콘·Badge에 미치는 영향까지 계산하고, 기존 alias로 안전하게 분리할 수 없으면 최소 범위의 component 역할 추가를 검토. `#D34520`은 필요성이 확인되기 전 추가하지 않음. |
| P1 | 공통 컴포넌트 | 기존 Button, Chip, Tabs, Badge, ScreenHeader, BottomNavigation의 크기·선·정렬 및 상태를 공통 원본에서 수정. 터치 44, 큰 버튼 텍스트 확대, 따뜻한 배경에서 상태 구분, 5개 화면의 인스턴스 참조 확인. |
| P1 | 도메인 컴포넌트 | MealCard의 `Status=Open/Full` × `Surface=Home/Management` 기존 조합과 홈 warm·관리 white 유지. 사진 비율·제목·메타·상태·인원 배치를 원본에서 일괄 보정. ProfileCard의 매칭 세로형·마이 원형은 역할 차이를 확인하고 필요한 경우에만 기존 컴포넌트 variant 확장. ChatListItem/AvatarGroup의 비율과 정렬을 공통으로 보정. |
| P2 | 화면별 한정 | 홈: 헤더와 목록 너비, 음식 사진 crop·섹션 정렬. 모집: 탭·관리 메뉴와 정원 겹침. 매칭: 프로필·제안 영역과 가로 버튼 배치 검토(기능·내역 연결 미결정 유지). 채팅: 다중 인물·시각·구분선·긴 미리보기. 마이: 원형 프로필·설정 행·토글 정렬. 중복되는 색·크기는 개별 화면에서 override하지 않는다. |
| P3 | 시각·구현 검증 | 기존 5개 화면을 375 기준으로 캡처해 원본과 비교하고 저장 경로를 갱신. 320/430 폭, 긴 제목·설명·인원 변화·텍스트 확대, 색 대비·터치·overflow·instances와 변수/스타일 binding을 확인한다. 기기 Safe Area·스크린리더·실제 스크롤은 개발 시 검증한다. |

**호출 절약 순서:** (1) 연결 가능할 때 기존 파일의 필요한 변수·스타일·컴포넌트 ID와 스크린 5개 현 상태를 묶어서 읽고 수정 전 기준을 기록한다. (2) 관련 변수/스타일과 공유 컴포넌트를 페이지별로 묶어 순차 수정한다. 원본 컴포넌트 변경으로 전파되는 부분은 개별 인스턴스를 중복 수정하지 않는다. (3) 화면마다 고유한 배치만 같은 파일에서 순차 보정한다. (4) 화면별 스크린샷 및 대표 상태와 바인딩·인스턴스를 묶어 읽어 검증하고 실패한 항목만 재수정한다. 실제 도구가 묶음 조회/수정을 지원하는지와 호출 한도는 재개 시 확인하며, 호출 횟수나 성공을 보장하지 않는다. 기존 세 페이지와 노드를 유지하고 새 파일을 만들지 않는다.

**구현 전 결정·확인:** 주요 버튼에 20/28 700을 사용할 때 원본과 충분히 유사하고 좁은 화면에 들어가는지; 작은 버튼의 `#D34520`을 쓸 필요가 있는지와 대비 여유; 제안된 세로 이미지 크기·crop 및 320 폭의 콘텐츠 밀도. 매칭의 두 넘기기 행동·제안 내역, 알림·신청/승인 대기·읽지 않음의 집계는 기존 미결정 상태를 유지한다. 이번 수치와 상태는 제품 정책 승인이나 시각 검수 완료가 아니다.

## 프레임 및 구현 대상 매핑

| 화면 | Figma 프레임 ID / 링크 | React 화면 후보 | 주요 컴포넌트 후보 |
|---|---|---|---|
| 홈 | [5:2](https://www.figma.com/design/Q2dQuRbiXPRrdvweSE3T9c?node-id=5-2) | `HomeScreen` (기존은 안내 화면만) | `ScreenHeader`, `RegionSelector`, `Chip`, `MealCard`, `BottomNavigation` |
| 매칭 | [5:40](https://www.figma.com/design/Q2dQuRbiXPRrdvweSE3T9c?node-id=5-40) | `MatchingScreen` | `ProfileCard`, `ProposalSummary`, `Button`, `BottomNavigation` |
| 모집 | [5:70](https://www.figma.com/design/Q2dQuRbiXPRrdvweSE3T9c?node-id=5-70) | `RecruitmentScreen` | `Tabs`, `Button`, `MealCard`, `Badge`, `BottomNavigation` |
| 채팅 | [5:107](https://www.figma.com/design/Q2dQuRbiXPRrdvweSE3T9c?node-id=5-107) | `ChatScreen` | `Chip`, `ChatListItem`, `Avatar`, `BottomNavigation` |
| 마이 | [5:146](https://www.figma.com/design/Q2dQuRbiXPRrdvweSE3T9c?node-id=5-146) | `MyScreen` | `ProfileCard`, `Toggle`, `SettingsRow`, `BottomNavigation` |

`HomeScreen` 외 위 이름은 구현 전 후보이다. 화면 프레임 ID는 실제 Figma 노드 ID이며 URL의 `node-id`에 `:`를 `-`로 바꿔 사용했다. 같은 이름의 Figma 컴포넌트를 React 구현 후보와 맞춘다. `MealCard`는 모집 도메인, `ProfileCard`는 프로필/매칭, `ChatListItem`은 채팅 도메인에 두고 범용 표현은 common에 둔다. 화면마다 사본을 만들지 않고 공통 컴포넌트 인스턴스를 사용한다.

## 기준 모바일 프레임 및 공통 구조

기준 프레임은 **375×812 논리 단위**, 흰색 배경이다. 캔버스의 예시 상단 안전 영역은 44, 헤더는 y=44 높이 64, 본문 뷰포트 y=108 높이 606, 하단 내비게이션 y=714 높이 64, 하단 안전 영역 y=778 높이 34다. 이 inset은 설계 예시이고 실제 기기 값은 `react-native-safe-area-context`에서 얻는다. 본문은 수직 스크롤이며 헤더·하단 메뉴는 고정, 본문 콘텐츠가 잘리지 않도록 마지막 항목 이후 24 여백을 둔다. 텍스트가 확대되면 헤더를 최소 56 이상으로 늘리고 가려지지 않게 조정한다.

본문은 세로 Auto Layout: 좌우 16, 상단 16, 하단 24, 항목 gap 16, 좌측 정렬. 공통 카드는 폭 `FILL`(기준 343), 높이 내용 `HUG`, padding 16, 반경 16. 짧은 메타 행 gap 8, 제목·본문 간 gap 4~8. 하단 메뉴는 5개 항목을 균등 분할하고 DEC-040 순서 **매칭·모집·홈·채팅·마이**를 따른다. 각각 최소 터치 44×44, 아이콘 24와 라벨 12, 활성 상태는 primary와 선택 상태를 함께 제공한다. Figma에서 공통 내비게이션 인스턴스는 연결된 아이콘과 라벨을 사용하며 아이콘은 같은 라이브러리의 24 크기 원본을 사용하며 React 패키지의 실제 도형과 선 두께 비교가 남아 있다.

반응형 제안은 `compact` 0–599, `medium` 600–839, `expanded` 840 이상, wide 좌우 24·콘텐츠 최대 폭 600 중앙 정렬이다. 주 축의 위치·가용 너비는 Auto Layout `FILL`, 콘텐츠 높이는 `HUG`, 아이콘·아바타·썸네일은 고정 크기를 사용한다. 절대 배치가 필요한 고정 헤더/바는 좌우 고정·수평 늘림, 바는 아래쪽 고정으로 설정한다. 고정 크기 프레임에서 텍스트 자르기는 허용하지 않는다. 실제 constraints·기기 회전·키보드와 글자 확대는 추후 Figma 및 기기 검증이 필요하다.

## 화면별 상세 배치와 상태

| 화면 | 본문 순서·세부 규격 (기준 폭 343) | 상태·행동 검토 |
|---|---|---|
| 홈 | 지역 선택 행: `FILL`, padding 16, radius 16, 텍스트/화살표 좌우 정렬. 음식 선택 Chip 행: 가로 Auto Layout gap 8, 폭 넘침 시 가로 스크롤. 섹션 제목 뒤 `MealCard` 목록, 카드 간 12~16. 썸네일 80×80, 정보 `FILL`, 이미지와 정보 gap 8~12. | 주 지역·보조 지역·현재 위치 선택, 지역 없음·확인 실패·만료, 빈 결과·조회 실패·로딩. 음식 필터와 알림은 기능 채택 미정. 승인 전 만남 장소 비공개. |
| 매칭 | `ProfileCard`는 이미지 80×80 또는 부재 표현 + 이름·구 단위 활동 지역·선택 소개, 가로 Auto Layout gap 12. 제안 안내 카드 padding 16, 아래 주요·보조 버튼 각각 최소 높이 48, 폭 `FILL`, 세로 gap 12~16. 제안 내역은 별도 진입 후보. | 후보 없음·사진/소개 없음·지역 숨김·로딩/오류, 보낸/받은 제안의 상태. 선택된 상대에게 날짜·시작/종료·음식·지역·만남 지점을 작성하는 흐름을 대체하지 않는다. CTA 및 내역 진입은 상세 동선 미승인. |
| 모집 | 상단 탭 3개는 가로 Auto Layout, 각 터치 최소 높이 44, 너비 균등 또는 내용에 맞춘 가로 스크롤. 작성 버튼 폭 `FILL`, 높이 최소 48. 목록 `MealCard`는 작성자 관리 변형과 상태·확정/정원·더보기 행동을 포함. | 내 신청과 받은 신청의 구분 및 배지 기준은 미정. 빈 목록·로딩·실패, 모집 중·마감·만료·재개, 승인 대기·거절·신청 종료와 승인 전 확인을 기존 설계대로 연결. |
| 채팅 | 필터 칩 행 가로 gap 8·최소 터치 44. `ChatListItem` 폭 `FILL`, 높이 최소 88, 아바타 48, 제목·최근 메시지는 세로 Auto Layout gap 4, 시각·화살표는 끝 정렬. 긴 제목·메시지는 가용 공간에 맞춰 줄바꿈 또는 생략 정책 검토. | 확정된 약속별 대화만 표시, 빈 목록·조회 실패·로딩과 취소 후 읽기 범위는 기존 결정 기준. 예정/지난 경계, 과거 메시지·미리보기의 노출은 미정. |
| 마이 | 자기 프로필 요약과 수정 진입, 사람 찾기 노출 설정 행 padding 16, 토글 트랙 48×28·터치 최소 44. 지역·설정 행은 최소 높이 56, 좌측 아이콘 24·라벨·우측 화살표, 세로 구분선은 장식용. | 사진/소개 없음, 노출 꺼짐·켜짐·변경 실패, 등록 지역 없음·최대 3개·확인 만료를 검토. 노출은 기본 꺼짐 DEC-053이고 모든 프로필 접근 공개를 의미하지 않는다. 설정 범위 미정. |

이미지 프레임은 아바타 원형과 썸네일 1:1, `FILL`/중앙 crop 기준이며 피사체 위치 보정은 자산별로 검토한다. 이미지 없이도 작동할 대체 상태를 제공한다. 원본의 생성 인물·음식은 사용권과 자산 출처가 확인되지 않아 현재 Figma에 넣지 않았다.

## 컴포넌트 및 상태

| Figma 컴포넌트 / ID | 현재 Figma 구성 | 구현 계약 및 보완 |
|---|---|---|
| `Button` [3:10](https://www.figma.com/design/Q2dQuRbiXPRrdvweSE3T9c?node-id=3-10) | Primary·Secondary 각각 기본·hover·pressed·focus·disabled·loading variant | 높이 48 이상, 반경 12, 내부 좌우 16. 표시와 접근성은 실제 구현에서 검증. loading 중 중복 방지와 결과 확인은 DEC-262. |
| `Chip` [3:15](https://www.figma.com/design/Q2dQuRbiXPRrdvweSE3T9c?node-id=3-15), `Tabs` [3:27](https://www.figma.com/design/Q2dQuRbiXPRrdvweSE3T9c?node-id=3-27) | 선택·기본·hover·pressed·focus·disabled variant | 선택 상태와 접근성 이름, 최소 44 터치 영역. 선택 상태와 상호작용 조합 variant를 추가했으며 실제 상태 전이는 구현 전이다. |
| `Badge` [3:22](https://www.figma.com/design/Q2dQuRbiXPRrdvweSE3T9c?node-id=3-22) | success·warning·error variant | 최소 높이 24, 좌우 8, 상태 문구 병기. 도메인 상태와 톤의 연결은 정책을 확인해 정한다. |
| `Card` [3:28](https://www.figma.com/design/Q2dQuRbiXPRrdvweSE3T9c?node-id=3-28), `Avatar` [3:31](https://www.figma.com/design/Q2dQuRbiXPRrdvweSE3T9c?node-id=3-31) | 기본 컴포넌트 | Card 기본 패딩 16·반경 16; Avatar 80 기본 및 48 중첩, 이미지·Fallback·Loading·Error variant. 크기별 variant와 실제 이미지 오류 동작은 후속. |
| `MealCard` [15:17](https://www.figma.com/design/Q2dQuRbiXPRrdvweSE3T9c?node-id=15-17), `ProfileCard` [3:40](https://www.figma.com/design/Q2dQuRbiXPRrdvweSE3T9c?node-id=3-40), `ChatListItem` [3:47](https://www.figma.com/design/Q2dQuRbiXPRrdvweSE3T9c?node-id=3-47) | MealCard는 Open/Full, 나머지는 기본 컴포넌트이며 화면은 인스턴스 사용 | 예시 데이터는 반복 표시. 역할별·누락 자산 variant, 인스턴스 텍스트 속성과 내용 확장 규칙 보완. |
| `BottomNavigation` [3:53](https://www.figma.com/design/Q2dQuRbiXPRrdvweSE3T9c?node-id=3-53), `ScreenHeader` [3:59](https://www.figma.com/design/Q2dQuRbiXPRrdvweSE3T9c?node-id=3-59) | 두 컴포넌트 모두 다섯 화면에서 인스턴스 | 아이콘 활성 색과 variant·반응형 constraints·고정 위치를 Figma에서 보완. |

상태 예시 프레임은 [Loading 5:179](https://www.figma.com/design/Q2dQuRbiXPRrdvweSE3T9c?node-id=5-179), [Empty 5:182](https://www.figma.com/design/Q2dQuRbiXPRrdvweSE3T9c?node-id=5-182), [Error 5:185](https://www.figma.com/design/Q2dQuRbiXPRrdvweSE3T9c?node-id=5-185), [Disabled 5:188](https://www.figma.com/design/Q2dQuRbiXPRrdvweSE3T9c?node-id=5-188)이다. 현재는 독립된 범용 정적 예시이며 각 화면의 실제 상태·재시도·처리 중 동작을 재현한 완성 화면은 아니다. 성공/실패/결과 불명확과 빈 결과는 서로 구별하고 기존의 미승인 공통 상태 제안 DEC-039와 핵심 동작 DEC-262를 구분한다.

## STEP 03-1 컴포넌트·토큰 감사

2026-12-12 Figma API로 읽어 확인한 결과다. 페이지 노드의 직접 바인딩 85개와 텍스트 스타일의 직접 바인딩 26개는 서로 중복될 수 있다. 양쪽과 alias를 따라가면 로컬 토큰 **128개 사용, 59개 미사용**이다. 사용은 설계 파일의 실제 속성 바인딩을 뜻하고 코드의 실행 사용 여부를 뜻하지 않는다. 미사용은 보류 중인 크기·접근성 터치 영역, 플랫폼 브레이크포인트·모션·그림자, 색상 용도, 굵기, 일부 semantic 간격과 컴포넌트 크기 등이다. 설계 중인 상태나 실행 환경에 필요한 토큰이므로 근거 없이 삭제하지 않았다.

- `primitive/opacity/disabled`의 기준은 0.45다. Figma opacity에 변수로 직접 연결하면 0.0045로 렌더링되는 것을 확인하여 잘못된 바인딩을 해제하고 컴포넌트 opacity 0.45를 직접 지정했다. 값 동기화는 수동이며 변환 방식 정리가 필요하다.
- 텍스트 `fontWeight`는 코드에서 문자열이고 Figma의 실제 글꼴 스타일로 표현되어 변수에 연결하지 못했다. `bodySmall`·`sectionSmall`은 코어 토큰에 독립 semantic 역할이 없어 primitive를 직접 참조한다. 그림자 style, 타입별 세부 binding과 색상·숫자 scope 최적화는 남아 있다.
- 버튼 `Primary/Secondary × Default/Hover/Pressed/Focus/Disabled/Loading` 12개, Chip/Tabs 각각 Default·Selected·Hover·Pressed·Focus·Disabled, Input Default·Focus·Error·Disabled, Toggle Off·On·Disabled, MealCard Open·Full, Badge Success·Warning·Error를 만들고 실제 이름을 읽어 확인했다. 당시 선택된 Chip/Tab의 hover·focus 조합과 toggle의 focus·pressed·disabled-on, Avatar의 크기/이미지 실패 및 도메인의 추가 상태는 시각 variant가 없었다. STEP 03-2의 보완은 아래에 기록한다. Loading은 텍스트로만 표시한다.
- 다섯 화면에서 `ScreenHeader`와 `BottomNavigation` 인스턴스를 확인했다. 홈은 Chip 5·MealCard 3, 매칭은 ProfileCard 1·Button 2, 모집은 Tabs 3·Button 1·MealCard 3, 채팅은 Chip 3·ChatListItem 4, 마이는 ProfileCard 1·Toggle 1·SettingsRow 5를 참조한다. 아바타와 아이콘도 중첩 인스턴스다. 지역 선택·제안 안내 등 한 번만 쓰인 영역은 독립 프레임으로 남았고, 범용 카드·입력·배지는 해당 예시 화면에서 아직 사용되지 않는다. 모든 가능 상태에 대한 재사용 검증은 아니다.
- 하단 메뉴에는 연결된 Simple Design System `Users`, `Clipboard`, `Home`, `Message circle`, `User`, 설정 행에는 `Chevron right` 인스턴스를 사용한다. 당시 여러 크기의 원본을 24로 축소했으며, STEP 03-2에서 24 크기 원본으로 교체했다. React 아이콘 패키지 방향은 아래 디자인 시스템 정책을 참고한다. 코드 의존성은 추가하지 않았다.

### Figma ↔ React Props 후보

아래는 구현 계약 후보이며 Figma TEXT/BOOLEAN component property나 Code Connect가 실제로 생성되었다는 뜻이 아니다. Figma는 variant 속성과 텍스트 인스턴스 override를 사용한다.

| Figma / React 이름 | 현재 variant | React props 후보 |
|---|---|---|
| `Button` | `Variant`, `State` | `variant`, `disabled`, `loading`, `onPress`, `children`, `accessibilityLabel` |
| `Chip`, `Tabs` | `State` | `selected`, `disabled`, `label`, `onPress`; 포커스·눌림은 시각 상태 |
| `Input` | `State` | `value`, `onChangeText`, `label`, `error`, `disabled`, `placeholder`; Figma Input 자체에는 별도 라벨이 없어 상위에서 제공 |
| `Toggle` | `State` | `value`, `onValueChange`, `disabled`, `accessibilityLabel` |
| `Badge` | `Tone` | `tone`, `children` |
| `Card`, `Avatar` | 기본 | `children`, `image`, `size`, `accessibilityLabel`; 사진 실패 처리는 후속 |
| `MealCard` | `Status` Open/Full | `meal`, `status`, `onPress`, `onMorePress`; 정원은 확정 인원·작성자 포함 |
| `ProfileCard`, `ChatListItem` | 기본 | `profile`/`chat`, `onPress`; 공개 범위·상태는 도메인에서 판단 |
| `ScreenHeader`, `BottomNavigation`, `SettingsRow` | 기본 | `title`, `subtitle`; `activeRoute`, `onNavigate`; `label`, `onPress` |

실제 연결된 주요 노드: [Input](https://www.figma.com/design/Q2dQuRbiXPRrdvweSE3T9c?node-id=13-298), [Toggle](https://www.figma.com/design/Q2dQuRbiXPRrdvweSE3T9c?node-id=13-308), [SettingsRow](https://www.figma.com/design/Q2dQuRbiXPRrdvweSE3T9c?node-id=13-316), [MealCard 변형](https://www.figma.com/design/Q2dQuRbiXPRrdvweSE3T9c?node-id=15-17). 기본 화면 프레임 ID는 유지했다.

## STEP 03-2 화면별 비교와 구현 명세

STEP 03-2 당시 원본과 Figma의 다섯 화면을 비교해 공통 주황·흰색·연한 주황 카드, 둥근 모서리와 카드 기반 밀도를 유지했다. 기본 화면은 375×812 검수 결과다. 아래 그림은 각 수정 후 Figma에서 생성한 1배 검수 스크린샷이다. 원본 대비 시각적 재현과 실제 정책 완성은 별개의 검토이며, 이 결과는 Draft다.

| 순서·화면 | 검수 이미지 | 원본과의 비교 및 실제 변경·남은 차이 |
|---|---|---|
| 1 홈 | [홈](../design/references/ui-2026-12-13/home.png) | 원본의 지역 선택·카테고리·음식 카드 3개를 유지. 실제 사진 형태의 AI 샘플과 서로 다른 예시 문구, 카드의 너비 Fill/긴 제목 줄바꿈을 반영. 원본의 알림 아이콘·더보기·메타 아이콘은 아직 없고 세 카드에 같은 사진을 사용한다. |
| 2 모집 | [모집](../design/references/ui-2026-12-13/recruitment.png) | 관리 탭·모집하기·3개 카드, 모집 중/마감을 유지하고 선택 탭에 밑줄을 추가. 원본의 카드별 더보기·배지·독립 이미지와 신청 건수 표시는 미완료. 마감 예시는 Full variant다. |
| 3 매칭 | [매칭](../design/references/ui-2026-12-13/matching.png) | 사람 소개·제안 안내·주요/보조 행동을 유지하고 가상 프로필 사진을 추가. 원본의 큰 직사각 사진·제안 세부 이미지 및 설정 아이콘은 아직 없으며 실제 제안 조건 입력·보낸/받은 내역은 연결 설계가 필요하다. 신청을 누르는 즉시 약속되는 것처럼 표현하지 않는다. |
| 4 채팅 | [채팅](../design/references/ui-2026-12-13/chat.png) | 필터와 약속별 행·최근 메시지를 유지하고 예시 문구를 분리했다. 원본의 복수 참여자 아바타, 시각·구분선·화살표 및 실제 읽지 않음 상태는 미완료. 4개 행의 같은 사람 사진은 검수용 반복 이미지다. |
| 5 마이 | [마이](../design/references/ui-2026-12-13/my.png) | 프로필·사람 찾기 노출·설정 행을 유지하고 꺼짐 상태와 프로필 샘플을 표시. 목록 간격을 8로 조정해 기본 폭에서 마지막 도움말까지 보이게 했다. 프로필 수정 버튼, 등록 동네 상세, 설정 아이콘 등 원본의 세부는 아직 보완이 필요하다. |

기본 화면은 공통 `ScreenHeader`·`BottomNavigation` 및 도메인 인스턴스를 사용한다. `MealCard`는 가로 Auto Layout, 썸네일 80×80 고정, 내부 텍스트 영역 Fill, 카드 최소 높이 126·내용에 따라 Hug이며 이미지와 내용 사이 8, 카드 padding 16, radius 16이다. 기본 카드의 실제 높이는 줄 높이 적용 후 약 128이다. 화면 본문 좌우 16, 기본 항목 간격 16, 마이 항목 간격 8; 내비게이션 콘텐츠 높이 64, 각 항목은 가용 폭을 균등 Fill한다. 헤더/본문은 좌우 stretch, 내비게이션과 하단 inset은 좌우 stretch·아래 고정. 실제 inset은 기기 값이며 프레임의 44/34는 예시다.

음식·프로필 이미지는 Figma AI로 생성한 가상의 검수용 샘플이며 1:1 `FILL` 중앙 crop, 둥근 썸네일 반경 12·아바타 원형이다. 아바타는 `Image`, `Fallback`, `Loading`, `Error` 변형을 갖는다. 실제 데이터의 미등록·로드 실패 시 회색 배경과 ‘사진 없음’ 대체 표현을 사용하고, 의미 있는 프로필 사진의 대체 텍스트와 이미지 권리·촬영 동의는 별도 구현 검토다. 같은 사진을 반복 사용한 채팅 예시는 실사용자나 참여자 수를 의미하지 않는다.

### 상태·상호작용

다음 Figma 프레임은 각 화면의 Loading / Empty / Error 정적 설계다. Empty 및 재시도 문구는 예시이며 DEC-039의 미승인 공통 처리 제안 상태를 바꾸지 않는다. 홈 빈 결과의 직접 모집은 DEC-033을 따른다. 매칭의 조건 입력, 위치 만료, 모집 마감·승인, 제안 만료 및 시간 충돌 등 개별 상태는 기존 설계대로 추가 상세화가 필요하다.

| 화면 | Loading | Empty | Error |
|---|---|---|---|
| 홈 | `27:231` | `27:292` | `27:355` |
| 모집 | `27:418` | `27:476` | `27:534` |
| 매칭 | `27:594` | `27:641` | `27:688` |
| 채팅 | `27:737` | `27:796` | `27:855` |
| 마이 | `27:916` | `27:979` | `27:1042` |

공통 `StatePanel` 27:21은 Loading/Empty/Error variant를 사용한다. 버튼·토글·칩은 텍스트와 역할을 함께 제공하며 상태 전이는 구현하지 않았다. Chip과 Tabs에 SelectedHover/SelectedPressed/SelectedFocus/SelectedDisabled를 추가했고 Tabs 선택 밑줄을 공통 컴포넌트에 추가했다. Toggle에 Off/On의 Focus·Pressed 및 OnDisabled를 보완했고 Avatar에는 Fallback/Loading/Error/Image를 추가했다. 적절한 스크린리더 상태, 키보드 포커스 순서, 실제 이미지 로딩 및 스피너 애니메이션은 기기 구현 시 검증한다.

### 반응형·접근성 점검

Figma에서 홈을 [320 폭 QA](https://www.figma.com/design/Q2dQuRbiXPRrdvweSE3T9c?node-id=29-626), [430 폭 QA](https://www.figma.com/design/Q2dQuRbiXPRrdvweSE3T9c?node-id=29-666)로 확인했다. 320에서 마지막 음식 칩은 가로 스크롤 영역으로 일부 잘리고, 하단 메뉴는 다섯 항목이 각각 약 60.8×56으로 44×44 기준을 넘는다. [320 긴 제목 QA](https://www.figma.com/design/Q2dQuRbiXPRrdvweSE3T9c?node-id=31-682)에서 카드가 약 176 높이로 늘어나며 제목과 메타가 겹치지 않았다. 이는 해당 샘플의 정적 검토이며 다른 화면, 매우 긴 소개·번역, 높이 변화·태블릿의 전수 검증은 아니다.

STEP 03-2 당시 토큰 계산 기준 본문/흰색 17.40:1, 흰색/당시 primary 5.08:1, 보조 텍스트/흰색 7.00:1이다. 하단 터치 대상과 버튼은 설계 치수를 확인했으나 이미지 위 글자·모든 상태 및 사용자 설정에서의 실제 렌더링 대조는 미검증이다. 실제 브라우저·기기의 폰트 확대, 텍스트 스케일, 안전 영역, 키보드, 스크린리더·터치, 동적 목록, reduced motion, 사진 로딩 실패와 색상 대비는 개발 단계에서 검증해야 한다. 스크롤 경계에서 화면이 일부 잘려 보이는 것은 고정 하단 메뉴 위의 스크롤 뷰포트이며 실제 스크롤 조작은 Figma 스크린샷만으로 검증하지 않았다.

## UI-REFINEMENT-01 공통 스타일 보정

두 번째 첨부는 프로젝트 원본과 동일하다. 시각 비교와 새 색·타이포그래피 규격, WCAG 대비와 화면별 차이는 [디자인 시스템 보정 기록](DESIGN_SYSTEM.md#ui-refinement-01-진행-상태)에 정리한다. 화면별 배치를 재설계하지 않았으며 주메뉴 순서는 DEC-040을 유지했다.

Figma 공통 브랜드 `primary` #EB6638, `onPrimary` #1A1A1A, hover/pressed #DB592D를 적용했다. 밝은 표면의 작은 강조 텍스트는 대비를 위해 #C83D12를 사용한다. `MealCard`는 `Status=Open/Full`과 `Surface=Home/Management`를 구분하고, 홈은 연한 주황·모집 관리는 흰색으로 설정했다. 기존 Figma·React 토큰 구조를 유지하며 두 브랜드 primitive와 두 카드 배경 토큰을 추가했다.

공통 title·section·bodyStrong·label·caption 값도 기존 Figma 변수와 토큰 파일에 반영했으나 **이후 Figma Starter MCP 호출 한도에 도달해 스크린샷 및 오버플로·인스턴스 검증을 하지 못했다.** 375×812에서 28/36 제목과 14/20 보조 문구가 64 높이 헤더에 들어가는지, 긴 카드 제목·메타, 탭·하단 메뉴와 접근성 확대에 문제가 없는지 우선 확인한다. 프로필 이미지 비율, 카드 padding·radius·border, 다른 아이콘의 선 두께 및 좁은 화면은 아직 변경·검증하지 않았다. 완료된 범위는 색상 및 모집 카드 배경의 변경 전후 화면 확인까지다. 저장된 이전 검수 이미지는 이 단계의 최종 결과가 아니다.

## 기본 화면 누락 요소 보완 — 2026-12-13

기존 Figma 기본 프레임과 컴포넌트를 유지하며 아래를 보완했다. 사용자 요청에 따른 **시각 예시**이며 알림·읽지 않음·건수의 산정이나 중복 버튼의 동작을 제품 정책으로 확정하지 않는다. 저장된 검수 이미지 다섯 장은 이번 변경을 반영하지만, 마지막 공통 내비게이션 활성 아이콘 색상 변경 **직전**의 캡처다. 현재 Figma는 활성 아이콘과 라벨이 primary 색이며, 최종 캡처 저장은 자동 승인 검토의 사용량 한도로 실행되지 않았다.

| 화면 | 반영한 요소 및 원본과의 비교 | 남은 차이·후속 |
|---|---|---|
| 홈 | 알림 벨과 예시 점, 섹션 더보기·화살표, 카드의 시간·모집 동네·음식 종류·인원 아이콘과 모집 상태/확정 인원을 표시. 원본처럼 이미지·조건이 함께 보인다. | 벨의 읽지 않음 산정, 알림 목록·더보기 범위와 실제 행동은 미정. 카드의 동네는 **모집 분류 동네**이며 승인 전 실제 만남 지역·장소가 아니다(DEC-210/211). 이미지가 반복되는 것은 검수 예시다. |
| 모집 | 각 작성자 카드에 44×44 관리 메뉴 영역, 신청 관리 `2`·승인 대기 `1` 예시, 모집 중/마감과 확정/정원 표시. | 건수의 대상·중복 관계와 관리 메뉴 항목·세부 화면은 미정. 작성자 포함 확정 인원만 분자, 승인 대기는 제외(DEC-066~068). 카운트는 가상 데이터다. |
| 매칭 | 프로필·제안 영역에 메뉴·날짜/시작·종료·지역/만남 지점 입력 안내, ‘넘어가기’·‘함께 식사 신청하기’·‘다른 분 보기’와 보낸/받은 제안 진입 예시. | 주요 버튼은 **제안 작성 화면 진입**으로 해석하고 전송·즉시 확정을 의미하지 않는다. 상대가 조건을 확인하고 수락해야 확정(DEC-017~019). 두 넘기기 버튼의 차이와 내역 연결·조건 입력 상세는 미정이므로 구현 전에 정해야 한다. 원본의 제안 사진과 큰 직사각 프로필은 그대로 복제하지 않았다. |
| 채팅 | 공통 `AvatarGroup` 3개 겹침, 최근 메시지 시각, 첫 행의 읽지 않음 점 예시. 제목·미리보기는 한 줄 말줄임. | 예시는 1개의 가상 사진과 2개의 fallback을 반복한다. 읽지 않음 집계·해제 시점과 시간 표시 규칙, 복수 기기 동기화는 미정. 원본의 행 구분선·화살표와 실제 프로필 조합은 후속이다. |
| 마이 | 프로필 수정 버튼, 등록 동네의 가상 예시, 사람 찾기 노출 토글, 설정별 아이콘·이동 표시. | 프로필 공개는 전체 프로필 공개가 아닌 사람 찾기 노출이며 기본 꺼짐(DEC-053). 설정의 마지막 행은 스크롤 아래로 이어진다. 프로필 수정·등록 지역·설정 상세는 별도 화면 설계 범위다. |

공통 `MealCard`는 시간·동네·음식·인원을 16 아이콘 + 12/18 보조 텍스트로 조합한다. 선택된 내비게이션 아이콘과 라벨은 primary, 나머지는 text 색이다. 메타 텍스트는 유동 폭·내용에 따른 높이로 늘어나고, 홈 320 폭의 긴 제목 예시를 다시 확인했다. 알림과 관리 메뉴의 실제 터치 영역은 44×44, 더보기는 59×44로 Figma에서 확인했다. `AvatarGroup`은 최대 3개 32×32 겹침의 **시각 예시**이며 인원은 별도 텍스트로 표시한다. 메시지 미리보기는 1줄 말줄임(내용 전체는 대화방에서 확인)으로 제안하며 의미 있는 메시지·시각과 읽지 않음은 접근성 이름에도 포함한다. 조회 실패와 빈 결과, 제안 전송 결과 처리는 기존 DEC-039/262의 승인 범위를 따른다.

### 구현 전 결정과 개발 단계 검증

- **구현 전 결정 필요:** 매칭의 ‘넘어가기’와 ‘다른 분 보기’가 같은 행동인지, 신청/승인 대기 숫자의 범위, 알림과 읽지 않음 산정·해제·목록 접근, 화면별 더보기·관리 메뉴의 실제 대상. 이 표시를 확정된 기능이나 데이터 계약으로 취급하지 않는다. 모집 승인 전 장소 비공개와 직접 제안 조건·수락 정책은 이미 정해진 기준을 유지한다.
- **별도 상세 설계:** 제안 조건 작성·받은/보낸 제안, 모집 작성·신청/승인 관리·더보기, 프로필 수정·동네 등록·각 설정 및 채팅 대화방. 이번에는 기본 화면만 다뤘다.
- **개발 단계 검증:** 실제 스크롤·스크린리더·Safe Area·키보드·글꼴 확대·작은 기기와 목록 동기화, 아이콘 패키지의 렌더링·버전, 긴 문자열의 실제 말줄임, 색상 대비·터치와 이미지 실패. Figma의 정적 검토는 실제 기기 결과가 아니다.
- **STEP 03-3 판단:** 기본 화면 시각 검토와 후속 설계 준비는 가능하다. 다만 위의 핵심 행동·집계가 미정이므로 이 화면을 완결된 비즈니스 동작 명세로 간주해 React 기능 구현을 시작할 준비가 되었다고 보지 않는다. STEP 03-3의 세부 범위와 위 결정은 별도 확인한다.

## 인계 전 남은 검증

- 각 화면의 실제 데이터 길이와 320·375·600 이상 폭, 글자 확대, 안전 영역, 키보드, 스크린리더, 포커스·터치 영역과 색 대비를 확인한다. STEP 03-2에서는 다섯 기본 화면, 홈 320/430과 긴 제목 및 홈 빈 상태의 스크린샷을 확인했다. 실제 기기 검증은 수행하지 않았다.
- 아이콘 라이브러리와 실제 이미지 권리를 결정하고, 프로필 사진 없는 상태를 포함해 개별 자산을 교체한다. 실제 crop을 확인한다.
- STEP 03-1 당시 187개 변수의 값·alias와 일부 실제 바인딩을 검증했으나 미사용 토큰과 그림자 스타일, 각 컴포넌트의 전체 variant·constraints·상태는 미완료다. 원본 토큰과 Figma의 변경 동기화는 수동이다.
- 가상 데이터와 디자인 상태는 실제 서버·기능·정책 검증이나 사용자 조사 결과가 아니다. Figma와 React 구현 사이 자동 Code Connect는 해당 React 컴포넌트가 만들어진 후 연결한다.

## 변경 이력

- 0.1.0 (2026-12-12): 실제 Figma 파일, 세 페이지·토큰·초기 컴포넌트·다섯 기본 화면·범용 상태 프레임의 링크와 상세 구현 명세, 미완료 범위 기록.

- 0.2.0 (2026-12-12): STEP 03-1의 Figma 토큰·스타일·컴포넌트·인스턴스 점검과 실제 변경, Props 후보 및 미완료를 기록.

- 0.3.0 (2026-12-13): STEP 03-2 기본 화면·상태 프레임, 샘플 이미지·상호작용·반응형 시각 검수와 남은 차이 기록.

- 0.4.0 (2026-12-13): 기본 화면의 누락 표시와 아이콘·제안 안내·참여자 묶음을 보완하고 정책 미결정 및 최종 이미지 저장 제약을 기록.

- 0.5.0 (2026-12-13): UI-REFINEMENT-01 색상·타이포그래피·용도별 카드 배경과 Figma 검수 제한 기록.

- 0.6.0 (2026-12-13): Figma 호출 없이 흰 버튼 글자 대안과 공통·화면별 후속 작업 및 일괄 검증 계획 기록.

- 0.7.0 (2026-12-13): React Native 공통 컴포넌트 초기 구현과 Figma 동기화 전 상태 연결.
