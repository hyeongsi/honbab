# 식사 동행 앱 프론트엔드

> FE-README-001 · 버전 0.2.0 · Draft · 작성 2026-12-12 / 수정 2026-12-13
> 작성: Codex · 담당/검토: 프로젝트 오너 · 목적: 앱 실행과 코드 배치 안내

Expo·React Native·TypeScript로 만드는 모바일 앱이다. 현재 Expo Router의 시작 경로와 홈 안내 화면만 구성되어 있으며, 모집·매칭 등 실제 서비스 기능과 서버 연동은 구현 전이다. 서비스 설계와 현재 진행 상황은 [프로젝트 README](../../README.md)를 확인한다.

## 설치와 실행

Node.js LTS와 npm이 필요하다. 아래 명령은 이 폴더(`frontend/johbab`)를 기준으로 한다.

```powershell
cd D:\workspace\honbab\frontend\johbab
npm ci
npx expo start
```

`npm ci`는 저장된 `package-lock.json` 기준으로 의존성을 설치한다. PC와 같은 네트워크에 연결된 휴대폰에서 Expo Go로 터미널의 QR 코드를 스캔하거나, 실행 중인 Android 에뮬레이터가 있다면 터미널에서 `a`를 누른다. 연결이 안 되면 `npx expo start --tunnel`을 시도한다. 기기·계정별 자세한 조건은 [Expo 실행 안내](https://docs.expo.dev/get-started/start-developing/)를 확인한다.

### 디자인 시스템 쇼케이스

개발 환경에서 `npx expo start --web`을 실행한 뒤 브라우저에서 `http://localhost:8081/design-system`을 연다. Expo가 다른 포트를 선택하면 터미널에 표시된 주소에 `/design-system`을 붙인다. 토큰 값과 공통 컴포넌트의 실제 렌더링·상호작용을 확인할 수 있다. 검색은 왼쪽의 카테고리와 키워드를 필터링한다. 라우트는 `__DEV__`에서만 콘텐츠를 표시하며 네이티브에서는 웹 전용 안내를 표시한다. 기존 개발용 `/component-review`도 유지한다.

쇼케이스의 [카테고리·프리뷰](src/features/design-system/Showcase.web.tsx)는 공통 [토큰](src/common/theme/tokens.ts)과 [컴포넌트](src/common/components/index.tsx)를 직접 사용한다. 현재 미구현인 컴포넌트·패턴과 웹/기기 간 차이는 쇼케이스의 Audit에서 확인한다. 쇼케이스 자체의 문서 레이아웃은 제품 UI 토큰 기준을 변경하지 않는다.

Patterns는 [원본 디자인](../../design/references/ui-2026-12-12/original.png)의 홈·모집·매칭·채팅·마이에서 반복되는 UI 조합을 375 기준의 검수 프레임으로 보여준다. 식사·프로필 사진은 별도 자산이 없어 자리 표시를 사용하며, 예시 버튼은 실제 서비스 동작에 연결되지 않는다. 재사용 패턴은 `src/common/components/patterns.tsx`에서 가져와 데이터와 콜백을 props로 전달한다. 구현 코드는 [PatternGallery.web.tsx](src/features/design-system/PatternGallery.web.tsx)에서 관리한다.

```powershell
npx tsc --noEmit  # TypeScript 검사
npm run lint      # 코드 스타일·오류 검사
```

## 현재 코드 구조

```text
frontend/johbab/
├── app.json                              # Expo 앱 설정
├── package.json                          # 의존성·명령어·라우터 진입점
├── assets/                               # 아이콘 등 정적 파일
├── App.tsx, index.ts                     # 생성 시 남은 기본 파일; 현재 진입점 아님
└── src/
    ├── app/
    │   ├── _layout.tsx                   # 전체 Stack 구성
    │   └── index.tsx                     # 시작 경로에서 홈 화면 연결
    ├── features/
    │   └── home/screens/HomeScreen.tsx   # 현재 홈 안내 화면
    └── common/                           # 공통 코드 배치 예정
```

`package.json`의 `expo-router/entry`에서 시작해 `src/app/_layout.tsx`를 거쳐 `src/app/index.tsx`가 `HomeScreen`을 불러온다. `src/app`의 파일은 Expo Router의 경로 또는 레이아웃이므로, 경로와 무관한 코드가 들어가지 않게 한다. [Expo Router 기본 개념](https://docs.expo.dev/router/basics/core-concepts/) · 열람 2026-12-12.

## 코드 배치 기준

| 위치 | 담는 코드 | 예시 |
|---|---|---|
| `src/app/` | 화면 경로·탭·스택 레이아웃 | 시작 경로 `index.tsx` |
| `src/features/<기능>/screens/` | 기능별 화면 | `home/screens/HomeScreen.tsx` |
| `src/features/<기능>/components/` | 해당 기능에 속한 UI | 모집 카드 |
| `src/features/<기능>/api/` | 해당 기능의 서버 요청 | 모집글 조회 |
| `src/features/<기능>/types/`, `utils/` | 해당 기능의 타입·변환 함수 | 모집 시간 표시 |
| `src/common/components/` | 여러 기능에서 쓰는 UI | 공통 버튼 |
| `src/common/api/` | 여러 요청에 공통인 설정 | API 주소·공통 요청 처리 |
| `src/common/theme/`, `types/`, `utils/` | 여러 기능의 공통 스타일·타입·보조 함수 | 색상·범용 날짜 변환 |

기능 구분은 `home`, `recruitment`, `matching`, `appointment`, `chat`, `member`, `auth`, `region`을 기준으로 한다. 예를 들어 홈에서 쓰는 모집 카드는 모집 기능에 속하므로 `recruitment/components`에 둘 수 있다. 공통 여부는 사용 위치와 책임을 보고 판단하며, 기능별 타입이나 업무 규칙을 `common`에 모으지 않는다.

빈 디렉터리는 Git에 저장되지 않는다. 새 화면·기능을 개발하면서 필요한 폴더와 파일을 추가한다. 현재 `src/navigation`은 비어 있고 Expo Router 경로에 연결되지 않는다. 다섯 주메뉴·탭과 나머지 기능 경로는 아직 구현되지 않았다.

## 변경 이력

- 0.1.0 (2026-12-12): 개발자용 실행 방법, 현재 Expo Router 구조와 코드 배치 기준 작성.

- 0.2.0 (2026-12-13): 개발 전용 디자인 시스템 쇼케이스 실행 방법과 코드 경로 추가.

## 채팅 실시간 수신 연결 현황

- `src/features/chat/realtime`에 React Native WebSocket 연결과 `messages/sync` 페이지 동기화가 있다. 네이티브는 세션이 제공하는 Bearer 토큰을 연결 헤더와 REST 요청에 사용하며, 브라우저 WebSocket은 해당 헤더를 지원하지 않아 REST 전체 재조회 폴링을 10초마다 수행한다. 토큰을 URL, 로컬 저장소 또는 공개 환경 변수에 넣지 않는다.
- 연결·재연결과 서버 신호마다 증분 페이지를 조회한다. 동기화 중 추가 신호가 오면 완료 후 다시 조회하고, 메시지 ID 문자열 기준으로 중복을 제거하고 오름차순 정렬한다. 메시지와 커서는 함께 메모리에만 보관한다. 앱 백그라운드 또는 화면 이탈 시 비우고 재진입하면 `afterId=0`부터 다시 조회한다. 웹 전체 재조회는 접근 권한 변경으로 사라진 메시지도 화면에서 제거한다.
- `ChatSessionProvider`는 향후 인증 계층에서 `{ accountId, apiBaseUrl, getAccessToken }`을 공급하는 연결 지점이다. 현재 로그인·토큰 발급과 실제 약속 목록이 없어 기본값은 세션 없음이다. 실제 서버가 돌려준 약속 ID를 가진 화면 이동에서 `source=server`를 명시해야 연결하며, 기존 숫자 샘플 채팅에는 연결하지 않는다. 라우트의 source와 ID는 인증 근거가 아니고 서버가 최종 권한을 검증한다. 토큰 갱신 및 계정 전환 때 인증 계층이 세션 값을 갱신해야 한다.
- 정책 종료 또는 REST 401/403/404는 대화 내용을 지우고 사용자 확인 전 자동 재연결하지 않는다. 네트워크 연결 실패는 지수 간격으로 재연결하고, 동기화 실패는 재시도한다. WebSocket의 인증 없는 브라우저 연결, 토큰 갱신·철회 정책과 재참여 전 이력은 미결정이다. 실제 인증과 백엔드 실환경 연결은 아직 구현하지 않았다. 메시지 전송과 약속 목록에 대해서는 아래 후속 현황을 따른다.
- 백엔드 `codex/backend-application-terms` 워크트리의 미커밋 WebSocket과 `GET /api/v1/appointments/{id}/messages/sync` 계약에 맞춘 구현으로, 기본 백엔드 인증·안전 게이트와 WebSocket은 꺼져 있다. 실제 단말, 서버·인증 제공자, WSS·다중 서버 환경에서는 아직 검증하지 않았다. 긴 대화의 전체 조회, 웹 10초 폴링과 메모리 사용량은 운영 전 성능 검토가 필요하다.

검사: `npx tsc --noEmit`, `npm run lint`, `node --test tests/*.test.mjs` (Node.js 24의 TypeScript 직접 실행 사용).

### 메시지 전송과 약속 목록 후속 현황

- 실제 대화 화면은 `POST /api/v1/appointments/{id}/messages`에 본문과 `Idempotency-Key`를 전송한다. Expo SDK의 `expo-crypto` UUID를 사용하며 요청 결과가 불명확하면 본문을 변경하지 못하게 하고 같은 키로 재시도한다. 확정 성공일 때만 입력을 비우고 메시지 동기화를 요청한다. 권한 오류는 서버 응답에 따르며 입력한 내용은 유지한다.
- 네이티브에서는 요청 전에 본문과 멱등 키를 `expo-secure-store`에 기록한다. 저장 실패 시 서버로 보내지 않는다. 계정·서버·약속을 기준으로 분리하고, 앱 재시작 후 서버의 대화 조회 권한을 확인한 다음 기록을 복구한다. 자동 발송하지 않으며 사용자가 같은 본문을 재시도할 때 기존 키를 사용한다. 완료 확인과 저장소 정리 사이의 중단도 복구한다. 로그아웃 시 메모리는 지우지만 미확정 기록은 다음 동일 계정 로그인까지 기기에 남는다. 이 기능 도입 전에 프로세스가 종료되어 사라진 메모리 기록은 복구할 수 없다.
- 브라우저에는 이 저장 방식이 없어 전송을 차단하고 안내한다. 조회는 기존처럼 가능하다. SecureStore는 기기 로컬 저장소이며 삭제·손상·기기 분실을 대비한 백업이 아니다. Android 앱 삭제 시 기록이 사라지고, iOS에서는 앱 재설치 후에도 Keychain 기록이 남을 수 있다. [Expo SecureStore 안내](https://docs.expo.dev/versions/v58.0.0/sdk/securestore/).
- 실제 인증 공급자는 서버가 검증한 안정적인 계정 ID와 해당 계정의 토큰을 함께 제공해야 한다. 계정 ID가 토큰 소유자와 다르거나 재사용되면 기기에 남은 기록이 잘못된 계정에 보일 수 있으므로 실제 인증 연동 전 이 계약을 보장해야 한다. 로그아웃·탈퇴 시 삭제, 보존 기한, 기기 변경 시 처리와 서버 멱등 키 보존 기간·결과 조회는 정책 결정이 필요하다. 서버가 멱등 기록을 먼저 삭제하면 오래된 요청의 재시도가 중복을 일으킬 수 있다.
- 저장 단계별 장애와 재시작은 테스트 대역으로 검증했다. 실제 기기에서 강제 종료·OS 저장소 실패·동시 프로세스와 서버 멱등 기록 만료는 검증하지 않았다. 저장소는 단일 앱 런타임의 요청 직렬화를 전제로 한다.
- `GET /api/v1/me/appointments`의 문서상 응답 계약을 사용하는 목록 어댑터와 로딩·빈 목록·오류·더 보기 화면을 추가했다. **백엔드 전용 작업 브랜치에 목록 API가 구현되었으며 두 작업 브랜치는 아직 통합·배포되지 않았다.** 실제 인증과 서버 연결 전까지는 오류 상태로 남는다. 예시 목록은 세션이 없을 때의 검수용이며 실제 목록으로 간주하지 않는다. 서버는 재참여·취소 등 접근 권한을 결정한다.
- 실제 동작에는 로그인된 `ChatSessionProvider`, 백엔드 API·보안 게이트·WebSocket 활성화, 실제 약속 ID와 모바일 HTTPS/WSS 구성이 필요하다. 브라우저 WebSocket 인증 방식은 미결정이라 REST 폴링을 사용한다. 테스트는 모의 응답을 사용했으며, 실제 계정·단말·서버 종단 간 전송은 검증하지 않았다.
- 목록 어댑터는 백엔드 테스트 서버의 실제 HTTP 응답으로 계약을 검증했다. 테스트 인증은 테스트용이며 실제 인증 제공자 검증을 대체하지 않는다.

### 미확정 메시지 서버 결과 조회

- 복구한 미확정 메시지는 사용자가 서버 결과를 확인할 수 있다. 서버가 본인·약속·본문에 해당하는 저장 완료를 확인할 때만 기기 기록을 지우고 대화를 동기화한다. `UNKNOWN`, 접근 제한, 통신 오류나 응답 오류는 미확정으로 남기며 새로운 키를 생성하지 않는다. 필요하면 기존 키와 본문으로 재시도한다.
- 백엔드 전용 브랜치의 결과 조회 API와 함께 배포해야 한다. 서버에 API가 없을 때 조회 실패로 표시하고 보관 기록을 유지한다. 서버 멱등 기록에는 현재 자동 삭제가 없으며 보존 기간·계정 삭제·기기별 보관 기간은 미확정이다. 테스트용 인증과 H2를 사용하는 실제 HTTP 통합 테스트는 실서비스 인증·MySQL·실제 단말 검증이 아니다.
