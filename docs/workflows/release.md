# 릴리스 빌드 및 Play 업로드 서명 워크플로
이 문서는 `main` 브랜치에서 검증된 커밋으로 릴리스 AAB를 빌드·서명하고 Google Play 내부 테스트에 업로드하는 절차와 버전·보안 규칙을 정의함.

## 버전 관리 규칙
애플리케이션 ID, SDK, JVM, `versionCode`, `versionName`은 [BuildConfig.kt](../../buildSrc/src/main/kotlin/com/imeanttobe/wol/config/BuildConfig.kt)를 단일 기준점으로 관리함.
- **단조 증가 원칙**: Google Play에 업로드하는 새 번들마다 `APPLICATION_VERSION_CODE`를 1씩 증가시키며 한 번 업로드한 값은 재사용하지 않음.
- **버전 이름 갱신**: `APPLICATION_VERSION_NAME`은 릴리스 목적에 맞춰 `develop`에서 수동 갱신한 뒤 `deploy` PR로 `main`에 반영함.
- **메타데이터 추적**: [.github/workflows/release.yml](../../.github/workflows/release.yml)은 [BuildConfig.kt](../../buildSrc/src/main/kotlin/com/imeanttobe/wol/config/BuildConfig.kt)에서 버전 정보를 읽어 서명 산출물 파일명(`imtwol-v<versionName>-<versionCode>-<shortSha>.aab`), `release-metadata.json`, 워크플로 요약에 커밋 SHA와 함께 기록함.

## GitHub 환경 및 브랜치 보호 계약
업로드 키 접근과 `main` 병합 경로를 환경·규칙·워크플로로 다중 격리함.
- **GitHub Environment (`Release`)**: 배포 대상 브랜치를 `main`으로 제한하고 아래 시크릿과 변수만 등록함(실제 키·암호 값은 저장소와 문서에 기재하지 않음).
  - Environment Secrets: `PLAY_UPLOAD_KEYSTORE_BASE64`, `PLAY_UPLOAD_STORE_PASSWORD`, `PLAY_UPLOAD_KEY_PASSWORD`
  - Environment Variables: `PLAY_UPLOAD_KEY_ALIAS`, `PLAY_UPLOAD_CERT_SHA256`
- **브랜치 규칙 (`Rule (develop)`, `Rule (main)`)**: `DELETION`·`NON_FAST_FORWARD` 차단, PR 필수, `Build and test`·`Instrumented test` 필수 상태 검사를 유지하며 `Rule (main)`은 머지 전 최신 브랜치 갱신과 `MERGE` 방식을 사용함.
- **`main` PR 소스·버전 검증**: [.github/workflows/main-pr-source-check.yml](../../.github/workflows/main-pr-source-check.yml)의 `Verify develop source branch` 체크가 동일 저장소의 `develop` 브랜치에서 열린 `main` 대상 PR인지 확인하고, `main`의 `BuildConfig.kt` 대비 `APPLICATION_VERSION_CODE`가 증가했는지 검증함(릴리스 태그 `v<versionName>-<versionCode>`가 아직 없는 첫 배포 및 기준 파일 최초 도입에 한해 예외 허용). `Rule (main)`의 필수 상태 검사에 등록해 병합을 차단함.
- **요금제 한계 보완**: 비공개 Free 저장소에서는 Rulesets 강제가 제한될 수 있으므로 `release.yml` 자체에서도 `refs/heads/main` 분기 확인, `Release` 환경 격리, 대상 커밋의 `Android CI` 통과 API 검증을 수행함.

## 릴리스 실행 및 서명 흐름
서명 작업은 Gradle 빌드와 완전히 분리된 잡에서 수행함.
- **배포 PR 준비**: `imtwol-deploy` 스킬 또는 수동 절차로 [배포 PR 템플릿](../../.github/PULL_REQUEST_TEMPLATE/deploy.md) 구조의 루트 `PR.md`를 작성하고, 제목 `[DEPLOY] v<versionName> (<versionCode>)`·base(`main`)·head(`develop`)·`--label deploy`로 사용자 승인 후 PR을 생성함.
- **사전 조건**: 위 `develop` → `main` 배포 PR을 머지한 뒤 `main`의 `HEAD` 커밋에서 [.github/workflows/ci.yml](../../.github/workflows/ci.yml)의 `Build and test`와 `Instrumented test`가 모두 성공해야 함.
- **수동 실행**: GitHub Actions에서 `Android Release AAB`([release.yml](../../.github/workflows/release.yml))를 `main` 브랜치 기준으로 `workflow_dispatch` 실행함.
- **1단계 (`build_release`)**: 시크릿 권한 없이 `Android CI` 통과를 검증한 뒤 `:app:bundleRelease`로 미서명 AAB를 생성해 `unsigned-release-aab` 아티팩트(보관 1일)로 전달함.
- **2단계 (`sign_release`)**: `environment: Release`가 지정된 별도 잡에서 `.github/scripts`만 최소 체크아웃해 Gradle 실행 없이 [.github/scripts/sign-release-aab.sh](../../.github/scripts/sign-release-aab.sh)를 수행함.
- **서명·검증 및 정리**: `$RUNNER_TEMP`에 임시 복원한 키스토어의 SHA-256 지문을 `PLAY_UPLOAD_CERT_SHA256`과 사전 대조한 뒤 `jarsigner`(`-storepass:env`, `-keypass:env`)로 서명하고, `jarsigner -verify`(`jar verified.`, 미서명 항목·만료 인증서 부재 확인)와 `keytool -printcert -jarfile`(단일 서명자 및 사후 지문 대조)를 통과하면 `signed-release-aab`(서명 AAB + `release-metadata.json`, 보관 14일)를 업로드함. 임시 키스토어는 `EXIT` 트랩과 `if: always()` 단계에서 즉시 삭제함.
- **3단계 (`publish_draft_release`)**: `sign_release`와 권한이 분리된 별도 후속 잡(`permissions: contents: write`, `environment` 미지정)에서 별도 `release-metadata` 아티팩트(`release-metadata.json` 단일 파일)만 내려받아 `applicationId`·커밋·버전 일치 및 태그 문자·중복 여부를 확인한 뒤 `v<versionName>-<versionCode>` Annotated Git 태그와 Draft GitHub Release(`release-metadata.json` 영구 첨부)를 생성함. 서명 AAB 바이너리는 14일 보관 아티팩트(`signed-release-aab`)에서만 제공함.

## 출시 체크리스트 및 보안 불변조건
키 유출을 차단하고 배포 PR부터 Play Console 업로드까지 누락 항목을 점검함.
- **보안 원칙**: 업로드 키스토어(`.jks`)와 암호는 저장소 외부에 암호화 백업하며, PR 워크플로·로그·Gradle 캐시·아티팩트에 포함되지 않도록 유지함. 시크릿 누락이나 인증서 SHA-256 불일치 시 배포 잡은 즉시 실패해야 함.
- **Play Console 출시 점검**:
  - `signed-release-aab`의 `release-metadata.json` 및 Draft GitHub Release(`v<versionName>-<versionCode>`)의 커밋 SHA·`versionCode`·`versionName`·`uploadCertSha256` 일치 확인
  - `ko` / `en` 출시 노트 작성 및 앱 표시 문구와 정합성 확인
  - 앱 정책·기능 변경 사항을 [listing.md](../../store/google-play/listing.md)에 반영하고 Play Console(또는 Play API) 등록정보와 일치 여부 확인
  - `AndroidManifest.xml` 권한 선언 변동 여부와 Play Console 권한·데이터 보안 선언 일치 확인
  - 개인정보처리방침 문서 및 스토어 등록 URL 최신성 확인
  - 내부 테스트 트랙 수동 업로드 후 `com.imeanttobe.wol`, Google 관리 Play App Signing, 등록된 업로드 인증서 SHA-256 지문 및 실기기 설치를 확인하고 Draft Release를 발행함
