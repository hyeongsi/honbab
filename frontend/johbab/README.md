# 식사 동행 앱 프론트엔드

> FE-README-001 · 버전 0.1.0 · Draft · 작성/수정 2026-12-12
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
