# Windows 톰캣 개발 배포

> Draft · 2026-12-30 · 대상: 개발 서버 운영자 · 목적: 통합 WAR 자동 빌드와 Windows 수신 배포

## 구성과 현재 제한

두 공개 저장소의 develop 변경 → GitHub 호스팅 빌드 → 통합 WAR 아티팩트 → Windows 작업 스케줄러의 수신 스크립트 → 독립 톰캣 ROOT 배포다. 커밋은 로컬에만 있으면 동작하지 않고 원격 develop에 푸시되어야 한다. CI 파일은 각 저장소 develop에 있어야 한다. 프론트 변경은 검증 후 백엔드 workflow_dispatch를 호출한다. GitHub에서 서버로 SSH를 열거나 공개 저장소에 self-hosted runner를 붙이지 않는다.

통합 빌드는 백엔드·프론트 SHA와 빌드 ID를 WAR에 기록한다. 수신 스크립트는 두 develop의 현재 SHA와 성공한 push/수동 실행의 WAR 기록이 모두 일치할 때만 배포한다. 동시 실행은 mutex로 막고, 기존 ROOT를 백업하고 톰캣을 내린 뒤 교체한다. 새 WAR의 HTTPS 빌드 ID를 확인하지 못하면 기존 ROOT를 복구한다. 중단된 작업은 다음 실행에서 journal을 읽고 복구한다. 네트워크 단절이나 전원 중단 시 다음 실행 전까지 서비스가 중단될 수 있으며, 복구 자체가 실패하면 사람이 로그·백업을 확인해야 한다. DB 변경은 롤백하지 않는다.

빌드 아티팩트는 7일 보존, 백업·실패 파일은 자동 삭제하지 않는다. 수신 스크립트와 작업 예약은 서버에 수동 설치하며, 배포 스크립트 자체의 변경은 서버에도 다시 복사해야 한다. 이 구성은 Windows PC가 켜져 있고 작업 스케줄러가 실행되는 동안에만 동작한다.

## 사전 조건

1. 개발 서버임을 확인하고 개발 전용 MySQL, 백업과 `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`를 톰캣 실행 계정에 설정한다. 이 프로젝트 기본 설정은 `ddl-auto: update`이므로 실사용 DB에 연결하지 않는다. 스키마 마이그레이션은 `db/flyway`와 API 문서의 절차를 별도로 검토한다. 배포 스크립트는 DB 마이그레이션을 실행하거나 되돌리지 않는다.
2. Java 21, GitHub CLI(`gh`), PowerShell, Tomcat 11을 설치한다. 톰캣의 HTTPS 인증서가 `hyeongsi.co.kr`에 유효하고 서버 PC의 8443에 연결되는지 확인한다. HTTPS 확인은 `curl.exe --resolve hyeongsi.co.kr:8443:127.0.0.1 https://hyeongsi.co.kr:8443/`을 쓴다. 인증서 검증을 끄지 않는다.
3. 톰캣을 작업 스케줄러와 같은 Windows 계정으로 시작할 수 있어야 하고, HTTPS 8443과 종료 포트 8005가 대상 톰캣에 속해야 한다. `D:\services\apache-tomcat-11.0.30\webapps\ROOT` 또는 ROOT.war가 있어야 최초 배포 시 기존 사이트를 백업할 수 있다. 다른 Tomcat 인스턴스나 Windows 서비스 관리자가 같은 프로세스를 동시에 제어하지 않도록 한다.
4. 현재 서버의 톰캣 HTTP 8080과 win-acme HTTP-01 인증의 내부 8080은 충돌할 수 있다. 인증서 발급·갱신 시 경합이 없도록 별도 포트 변환 또는 인증 방식과 자동 갱신을 설정하고 실제 갱신을 검증한다. `redirectPort`만으로 전체 HTTP가 HTTPS로 전환되지는 않는다.
5. 현재 백엔드 인증 설정이 없으면 API는 기본 차단된다. 이번 배포는 인증·실사용 데이터 연동의 완성을 뜻하지 않는다. 화면 검수용 경로 및 샘플 화면이 포함되어 있으므로 인터넷 공개 전 범위를 검토한다.

## GitHub 설정

1. 두 작업 브랜치를 검토하고 각각 원격 develop에 반영한다. 백엔드 Actions 탭에서 `Build backend WAR`가 실행 가능한지 확인한다.
   GitHub의 `workflow_dispatch`는 동일 경로 `.github/workflows/build-war.yml`이 백엔드 기본 브랜치에도 존재해야 동작한다. 기본 브랜치가 main이고 해당 파일이 없다면 프론트에서 호출되지 않는다. main에 대한 별도 승인·검토 후 등록하며, 단순히 develop에 파일이 있는 것만으로 해결되지 않는다. [GitHub 이벤트 조건](https://docs.github.com/en/actions/reference/workflows-and-actions/events-that-trigger-workflows#workflow_dispatch)
2. 프론트 저장소 Settings → Secrets and variables → Actions에 `BACKEND_WORKFLOW_TOKEN`을 등록한다. 별도의 GitHub 자격 증명에는 **백엔드 저장소의 Actions write와 Contents read만** 허용하고, 만료·회수 계획을 둔다. 개인 액세스 토큰의 소유자는 해당 워크플로 실행 권한도 있어야 한다. 값은 코드·로그·채팅에 넣지 않는다.
3. 양쪽 develop 직접 푸시 및 워크플로 변경 권한을 신뢰하는 사용자로 제한하고 보호 규칙과 2단계 인증을 사용한다. develop 코드와 워크플로는 서버에서 실행될 WAR를 만드는 신뢰 경계다. `pull_request` 빌드 결과는 서버가 가져오지 않는다.
4. 백엔드 develop 변경 시 통합 빌드가 실행되는지, 프론트 develop 변경 시 프론트 검사가 끝난 뒤 백엔드 통합 빌드가 호출되는지 Actions에서 확인한다. 프론트가 다시 변경되어 SHA가 오래된 빌드는 실패하도록 되어 있다. GitHub 정책·토큰 권한에 따라 dispatch가 실패하면 프론트 workflow가 실패하며 이를 확인해 재실행해야 한다.

## 서버 수신 작업 준비

1. 운영 중인 `ROOT`와 인증서, DB를 백업한다. develop용 호스트에만 사용한다. 백엔드 저장소에서 검토된 버전의 `scripts/deploy-windows.ps1`, `scripts/run-deploy-task.ps1`을 `D:\services\honbab-deploy\scripts`에 복사한다. 대상 톰캣 경로가 다르면 작업 명령에 `-TomcatHome`을 지정한다. 스크립트 디렉터리와 배포 상태 디렉터리는 신뢰할 수 있는 관리자·실행 계정만 수정하도록 Windows ACL을 설정한다.
2. 서버에서 사용할 별도의 읽기 전용 GitHub 토큰에 백엔드 저장소 Actions read와 두 저장소 Contents read를 부여한다. `gh`는 토큰을 통해 Actions 아티팩트와 커밋을 조회한다. 스케줄러 실행 **동일 Windows 계정**으로 아래를 실행하고 토큰을 프롬프트에 직접 입력한다. DPAPI 암호문은 같은 PC·같은 계정에서만 복호화하도록 사용한다.

   ```powershell
   New-Item -ItemType Directory -Force D:\services\honbab-deploy | Out-Null
   Read-Host 'GitHub 읽기 토큰' -AsSecureString | ConvertFrom-SecureString |
     Set-Content D:\services\honbab-deploy\github-token.dpapi
   ```

   토큰 파일 ACL을 해당 계정과 관리자에게만 제한하고, 토큰은 만료 전에 회전한다. DPAPI 파일을 Git에 넣거나 다른 계정에 복사하지 않는다. 실행 중 토큰은 해당 계정의 프로세스 환경에 일시적으로 존재한다.
3. 같은 계정으로 데이터베이스 환경 변수와 `gh --version`, `java -version` 및 HTTPS probe를 확인한다. 톰캣이 현재 정상 동작 중이고 가장 최근 통합 빌드가 성공했을 때에만, 서비스 중단이 발생할 수 있음을 감안하여 다음 명령을 한 번 실행한다.

   ```powershell
   powershell.exe -NoProfile -ExecutionPolicy Bypass -File D:\services\honbab-deploy\scripts\run-deploy-task.ps1
   ```

   이 명령은 실제 ROOT를 교체할 수 있다. 최초 수동 실행 후 HTTPS 화면, `/matching` 직접 접속과 새로고침, `/api` 인증 차단, 실제 인증·DB 연결, 톰캣 로그를 확인한다. API 인증이 미구성인 경우 차단이 정상이다.
4. Windows 작업 스케줄러에서 새 작업을 만들고 위 계정으로 실행한다. 트리거는 시작 시와 1~5분마다 반복을 설정하고, 동시 인스턴스는 새 인스턴스를 시작하지 않도록 설정한다. 동작은 `powershell.exe`, 인수는 `-NoProfile -ExecutionPolicy Bypass -File "D:\services\honbab-deploy\scripts\run-deploy-task.ps1"`이다. 기존 백업·복구와 HTTPS 확인이 끝난 뒤 활성화한다. 결과 및 실패 알림·로그 보존은 운영자가 별도로 설정하고 확인해야 한다.

## 로컬 검증과 복구

- `scripts/test-deploy-windows.ps1 -TestRoot <새 빈 경로>`는 가짜 GitHub/Tomcat으로 성공, 상태 검사 실패, 중단 복구를 검사한다. 실제 GitHub·서비스는 건드리지 않는다.
- `scripts/test-external-tomcat.ps1 -TestRoot <새 빈 경로> -H2Jar <H2 jar>`는 별도 Tomcat base, 127.0.0.1:19089와 임시 H2로 WAR를 검사한다. 실제 DB·포트 8443·운영 ROOT는 사용하지 않는다.
- 실패 시 작업 스케줄러 기록, 톰캣 logs, `D:\services\honbab-deploy\active-deployment.json`과 `backup-*`를 확인한다. active journal이 있다면 임의 삭제하지 않는다. 다음 실행은 복구부터 시도한다. 자동 복구도 실패하면 작업을 중지하고 백업 상태를 확인해 수동 복구한다. 백업 경로와 개인키·토큰을 외부에 공개하지 않는다.

참고: [Spring Boot WAR 배포](https://docs.spring.io/spring-boot/how-to/deployment/traditional-deployment.html), [Expo 웹 배포](https://docs.expo.dev/guides/publishing-websites/), [GitHub 자체 실행기 보안](https://docs.github.com/en/actions/reference/security/secure-use), [Tomcat TLS](https://tomcat.apache.org/tomcat-11.0-doc/ssl-howto.html). 확인 2026-12-30.
