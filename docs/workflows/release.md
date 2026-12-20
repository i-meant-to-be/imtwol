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
- **`main` PR 소스 브랜치 제한**: [.github/workflows/main-pr-source-check.yml](../../.github/workflows/main-pr-source-check.yml)의 `Verify develop source branch` 체크가 `develop` 외 브랜치에서 열린 `main` 대상 PR을 실패 처리하므로 `Rule (main)`의 필수 상태 검사에 등록해 병합을 차단함.
- **요금제 한계 보완**: 비공개 Free 저장소에서는 Rulesets 강제가 제한될 수 있으므로 `release.yml` 자체에서도 `refs/heads/main` 분기 확인, `Release` 환경 격리, 대상 커밋의 `Android CI` 통과 API 검증을 수행함.

## 릴리스 실행 및 서명 흐름
서명 작업은 Gradle 빌드와 완전히 분리된 잡에서 수행함.
- **사전 조건**: `develop` → `main` 배포 PR 머지 후 `main`의 `HEAD` 커밋에서 [.github/workflows/ci.yml](../../.github/workflows/ci.yml)의 `Build and test`와 `Instrumented test`가 모두 성공해야 함.
- **수동 실행**: GitHub Actions에서 `Android Release AAB`([release.yml](../../.github/workflows/release.yml))를 `main` 브랜치 기준으로 `workflow_dispatch` 실행함.
- **1단계 (`build_release`)**: 시크릿 권한 없이 `Android CI` 통과를 검증한 뒤 `:app:bundleRelease`로 미서명 AAB를 생성해 `unsigned-release-aab` 아티팩트(보관 1일)로 전달함.
- **2단계 (`sign_release`)**: `environment: Release`가 지정된 별도 잡에서 `.github/scripts`만 최소 체크아웃해 Gradle 실행 없이 [.github/scripts/sign-release-aab.sh](../../.github/scripts/sign-release-aab.sh)를 수행함.
- **서명·검증 및 정리**: `$RUNNER_TEMP`에 임시 복원한 키스토어의 SHA-256 지문을 `PLAY_UPLOAD_CERT_SHA256`과 사전 대조한 뒤 `jarsigner`(`-storepass:env`, `-keypass:env`)로 서명하고, `jarsigner -verify`(`jar verified.`, 미서명 항목·만료 인증서 부재 확인)와 `keytool -printcert -jarfile`(단일 서명자 및 사후 지문 대조)를 통과하면 `signed-release-aab`(서명 AAB + `release-metadata.json`, 보관 14일)를 업로드함. 임시 키스토어는 `EXIT` 트랩과 `if: always()` 단계에서 즉시 삭제함.

## 보안 불변조건 및 Play Console 업로드 점검
키 유출을 차단하고 첫 배포 및 후속 배포 산출물의 정합성을 확인함.
- **보안 원칙**: 업로드 키스토어(`.jks`)와 암호는 저장소 외부에 암호화 백업하며, PR 워크플로·로그·Gradle 캐시·아티팩트에 포함되지 않도록 유지함. 시크릿 누락이나 인증서 SHA-256 불일치 시 배포 잡은 즉시 실패해야 함.
- **Play Console 확인**: 내려받은 `signed-release-aab`의 `release-metadata.json`을 확인한 뒤 내부 테스트 트랙에 수동 업로드해 `com.imeanttobe.wol`, Google 관리 Play App Signing, 등록된 업로드 인증서 SHA-256 지문 및 내부 테스터 실기기 설치를 확인함.
