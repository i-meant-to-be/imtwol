# 릴리스 빌드 및 Play 업로드 서명 워크플로
이 문서는 `main` 브랜치에서 검증된 커밋으로 릴리스 AAB를 빌드·서명하고 Google Play 내부 테스트에 업로드하는 절차와 버전·보안 규칙을 정의함.

## 버전 관리 규칙
애플리케이션 ID, SDK, JVM, `versionCode`, `versionName`은 [BuildConfig.kt](../../buildSrc/src/main/kotlin/com/imeanttobe/wol/config/BuildConfig.kt)를 단일 기준점으로 관리함.
- 앱에 표시되는 `APPLICATION_VERSION_NAME`은 `MAJOR.MINOR.PATCH` 형식으로 관리함. Git 태그는 `v<versionName>-<versionCode>` 형식을 사용함.
- `APPLICATION_VERSION_CODE`는 새 Play 업로드용 번들을 준비할 때마다 마지막으로 사용한 코드에서 1씩 증가시키며, 한 번 업로드한 값은 재사용하지 않음. 배포 전에 `main`과 Play Console의 최신 사용 코드를 확인함.
- 배포용 버전 값은 `develop`에서 갱신하고 `deploy` PR로 `main`에 반영함.
- **메타데이터 추적**: [.github/workflows/release.yml](../../.github/workflows/release.yml)은 [BuildConfig.kt](../../buildSrc/src/main/kotlin/com/imeanttobe/wol/config/BuildConfig.kt)에서 버전 정보를 읽어 서명 산출물 파일명(`imtwol-v<versionName>-<versionCode>-<shortSha>.aab`), `release-metadata.json`, 워크플로 요약에 커밋 SHA와 함께 기록함.

### 버전 이름 증가 기준
직전 정식 출시 버전부터 누적된 변경을 사용자 영향과 호환성에 따라 분류함.
- **주 버전(`MAJOR`)**은 기존 즐겨찾기나 백업을 사용할 수 없게 되거나 핵심 기능을 제거하는 등 호환성이 깨지는 경우에 올림.
- **부 버전(`MINOR`)**은 호환성을 유지하면서 즐겨찾기 내보내기 같은 기능을 추가·확장하거나 주요 사용 흐름을 개선할 때 올림.
- **수정 버전(`PATCH`)**은 브로드캐스트 WoL 송신 오류 수정처럼 기존 동작을 복구하거나 호환성을 유지하면서 소규모 품질 개선을 배포할 때 올림.
- 여러 변경이 포함되면 가장 높은 자리만 한 번 올리고 하위 자리는 `0`으로 초기화함. `1.4.2` 이후 기능 추가와 버그 수정을 함께 배포하면 `1.5.0`으로 정함.
- 버전은 배포 단위로 결정함. 문서 수정처럼 앱 배포가 필요 없는 변경에서는 버전을 유지함.

### 첫 정식 출시와 내부 테스트
기존 사전 릴리스 태그 `v1.0-1`을 보존하고 이후 새 번들부터 세 자리 형식을 적용함.
- `1.0`이 내부 테스트에만 사용됐고 마지막 사용 코드가 `1`이면 첫 정식 출시용 새 번들은 `1.0.0`과 코드 `2`로 준비함. 이때 Git 태그는 `v1.0.0-2`임. 이미 `1.0`을 정식 출시했다면 `1.0.0`에 해당하는 기준 버전으로 보고 누적 변경에 따라 다음 버전을 결정함.
- 같은 출시 후보를 위한 새 번들은 버전 이름을 유지하고 코드만 올림. `1.0.0` 후보의 오류를 수정해 다시 올리면 코드 `3`과 태그 `v1.0.0-3`을 사용함. 후보의 배포 범위가 바뀌면 증가 기준을 다시 적용함.
- 검증한 동일 번들을 내부 테스트에서 정식 트랙으로 승격할 때는 버전 이름, 코드, 기존 태그를 유지함. 출시 단계는 Play 트랙과 GitHub 사전 릴리스 상태로 구분함.

## GitHub 환경 및 브랜치 보호 계약
업로드 키 접근과 `main` 병합 경로를 환경·규칙·워크플로로 다중 격리함.
- **저장소 Actions Variables**에 `ADMOB_APP_ID`와 `ADMOB_BANNER_AD_UNIT_ID`를 등록함. 미서명 AAB 빌드 단계에만 전달하며, 값이 빠져 있거나 형식이 잘못됐거나 Google 공식 테스트 ID(`ca-app-pub-3940256099942544`)를 사용하면 빌드가 실패함. 로컬 릴리스 빌드는 같은 이름의 Gradle 속성이나 환경 변수로 값을 받으며 Gradle 속성을 우선함.
- **GitHub Environment (`Release`)**: 배포 대상 브랜치를 `main`으로 제한하고 Play 업로드 서명용 시크릿과 변수만 등록함(실제 키·암호 값은 저장소와 문서에 기재하지 않음).
  - Environment Secrets: `PLAY_UPLOAD_KEYSTORE_BASE64`, `PLAY_UPLOAD_STORE_PASSWORD`, `PLAY_UPLOAD_KEY_PASSWORD`
  - Environment Variables: `PLAY_UPLOAD_KEY_ALIAS`, `PLAY_UPLOAD_CERT_SHA256`
- **GitHub Environment (`Play Internal`)**: 배포 대상 브랜치를 `main`으로 제한하고 Google Play 내부 테스트 업로드용 OIDC 변수만 별도 격리해 등록함(업로드 키와 같은 잡에 공존시키지 않으며 장기 JSON 키는 사용하지 않음).
  - Environment Variables: `GCP_WIF_PROVIDER`, `GCP_PLAY_SERVICE_ACCOUNT`
  - GCP·Play Console 권한: `androidpublisher.googleapis.com` 및 `iamcredentials.googleapis.com`을 활성화하고 Workload Identity Federation 속성 조건을 `i-meant-to-be/imtwol`·`refs/heads/main`·`Play Internal`로 제한하며, Play Console `사용자 및 권한`에서는 `imtwol` 앱의 읽기 전용 앱 정보 조회와 테스트 트랙 출시 권한만 부여함.
- **브랜치 규칙 (`Rule (develop)`, `Rule (main)`)**: `DELETION`·`NON_FAST_FORWARD` 차단, PR 필수, `Build and test`·`Instrumented test` 필수 상태 검사를 유지하며 `Rule (main)`은 머지 전 최신 브랜치 갱신과 `MERGE` 방식을 사용함.
- **`main` PR 소스·버전 검증**: [.github/workflows/main-pr-source-check.yml](../../.github/workflows/main-pr-source-check.yml)의 `Verify develop source branch` 체크가 동일 저장소의 `develop` 브랜치에서 열린 `main` 대상 PR인지 확인하고, `main`의 `BuildConfig.kt` 대비 `APPLICATION_VERSION_CODE`가 증가했는지 검증함(릴리스 태그 `v<versionName>-<versionCode>`가 아직 없는 첫 배포 및 기준 파일 최초 도입에 한해 예외 허용). `Rule (main)`의 필수 상태 검사에 등록해 병합을 차단함.
- **요금제 한계 보완**: 비공개 Free 저장소에서는 Rulesets 강제가 제한될 수 있으므로 `release.yml`과 `play-internal-upload.yml` 자체에서도 `refs/heads/main` 분기 확인, 환경 격리, 선행 워크플로 통과 API 검증을 수행함.

## 릴리스 실행 및 서명 흐름
서명 작업은 Gradle 빌드와 완전히 분리된 잡에서 수행함.
- **배포 PR 준비**: `imtwol-deploy` 스킬 또는 수동 절차로 [배포 PR 템플릿](../../.github/PULL_REQUEST_TEMPLATE/deploy.md) 구조의 루트 `PR.md`를 작성하고, 제목 `[DEPLOY] v<versionName> (<versionCode>)`·base(`main`)·head(`develop`)·`--label deploy`로 사용자 승인 후 PR을 생성함.
- **사전 조건**: 위 `develop` → `main` 배포 PR을 머지한 뒤 `main`의 `HEAD` 커밋에서 [.github/workflows/ci.yml](../../.github/workflows/ci.yml)의 `Build and test`와 `Instrumented test`가 모두 성공해야 함.
- **수동 실행**: GitHub Actions에서 `Android Release AAB`([release.yml](../../.github/workflows/release.yml))를 `main` 브랜치 기준으로 `workflow_dispatch` 실행함.
- **1단계 (`build_release`)**: 시크릿 권한 없이 `Android CI` 통과를 검증한 뒤 `:app:bundleRelease`로 미서명 AAB를 생성해 `unsigned-release-aab` 아티팩트(보관 1일)로 전달함.
- **2단계 (`sign_release`)**: `environment: Release`가 지정된 별도 잡에서 `.github/scripts`만 최소 체크아웃해 Gradle 실행 없이 [.github/scripts/sign-release-aab.sh](../../.github/scripts/sign-release-aab.sh)를 수행함.
- **서명·검증 및 정리**: `$RUNNER_TEMP`에 임시 복원한 키스토어의 SHA-256 지문을 `PLAY_UPLOAD_CERT_SHA256`과 사전 대조한 뒤 `jarsigner`(`-storepass:env`, `-keypass:env`)로 서명하고, `jarsigner -verify`(`jar verified.`, 미서명 항목·만료 인증서 부재 확인)와 `keytool -printcert -jarfile`(단일 서명자 및 사후 지문 대조)를 통과하면 `signed-release-aab`(서명 AAB + `release-metadata.json`, 보관 14일)를 업로드함. 임시 키스토어는 `EXIT` 트랩과 `if: always()` 단계에서 즉시 삭제함.
- **3단계 (`publish_draft_release`)**: `sign_release`와 권한이 분리된 별도 후속 잡(`permissions: contents: write`, `environment` 미지정)에서 별도 `release-metadata` 아티팩트(`release-metadata.json` 단일 파일)만 내려받아 `applicationId`·커밋·버전 일치 및 태그 문자·중복 여부를 확인한 뒤 `v<versionName>-<versionCode>` Annotated Git 태그와 Draft GitHub Release(`release-metadata.json` 영구 첨부)를 생성함. 서명 AAB 바이너리는 14일 보관 아티팩트(`signed-release-aab`)에서만 제공함.

## Google Play 내부 테스트 업로드 흐름
`release.yml`에서 서명·검증된 `signed-release-aab` 아티팩트를 별도 워크플로에서 내려받아 Google Play Developer API v3로 `internal` 트랙에 자동 업로드함.
- **수동 실행 및 동시성 제어**: `Android Release AAB` 성공 후 GitHub Actions에서 `Google Play Internal Upload`([play-internal-upload.yml](../../.github/workflows/play-internal-upload.yml))을 `main` 브랜치 기준으로 `workflow_dispatch` 실행함. 선택 입력 `release_run_id`를 비우면 해당 `main` 커밋의 최신 성공 `release.yml` 실행을 자동 조회하며, `concurrency` 그룹(`play-internal-upload-${{ github.ref }}`, `cancel-in-progress: false`)으로 동시 업로드를 직렬화함.
- **아티팩트 무결성 검증 및 OIDC 인증**: `environment: Play Internal`이 지정된 격리 잡(`permissions: contents: read, actions: read, id-token: write`)에서 `.github/scripts`만 최소 체크아웃하고 검증된 `release.yml` 실행의 `signed-release-aab`를 내려받음. OIDC 토큰 발급 전에 [.github/scripts/upload-play-internal.sh](../../.github/scripts/upload-play-internal.sh) `--validate-only`로 `applicationId`(`com.imeanttobe.wol`), `commitSha`, `aabSha256` 일치를 확인한 뒤 `google-github-actions/auth`로 `androidpublisher` 스코프의 단기 `access_token`을 발급받음.
- **중복 `versionCode` 멱등성 및 업로드 정리**: `edits.insert` 후 `edits.tracks.get(internal)`로 동일 `versionCode`가 이미 반영됐는지 확인해 이미 존재하면 기존 릴리스 상태를 요약에 기록하고 `edits.delete` 후 정상 종료(중복 출시 방지)함. 타 트랙이나 번들 라이브러리에 동일 `versionCode`가 존재하면 오류로 중단하며, 신규 버전은 `edits.bundles.upload`(응답 `versionCode`·`sha256` 대조) → `edits.tracks.update`(`internal`, `completed`) → `edits.commit` 순서로 반영하고 미커밋 편집 세션과 임시 인증 헤더 파일은 `EXIT` 트랩에서 즉시 삭제함.

## 출시 체크리스트 및 보안 불변조건
키 유출과 과도한 권한 부여를 차단하고 배포 PR부터 내부 테스트 검증·정식 승격까지 누락 항목을 점검함.
- **보안 원칙**: 업로드 키스토어(`.jks`)와 암호는 저장소 외부에 암호화 백업하며, PR 워크플로·로그·Gradle 캐시·아티팩트에 포함되지 않도록 유지함. Play Developer API는 장기 JSON 키 없이 OIDC 단기 인증만 사용하며 `Release`·`Play Internal` 환경을 분리함. 시크릿·변수 누락, 인증서 SHA-256 불일치, AAB 해시 불일치 시 배포 잡은 즉시 실패해야 함.
- **Play Console 출시 점검**:
  - `signed-release-aab`의 `release-metadata.json`, Draft GitHub Release(`v<versionName>-<versionCode>`), `Google Play Internal Upload` 요약의 커밋 SHA·`versionCode`·`versionName`·`aabSha256`·`uploadCertSha256` 일치 확인
  - `ko` / `en` 출시 노트 작성 및 앱 표시 문구와 정합성 확인
  - 앱 정책·기능 변경 사항을 [listing.md](../../store/google-play/listing.md)에 반영하고 Play Console(또는 Play API) 등록정보와 일치 여부 확인
  - `AndroidManifest.xml` 권한 선언 변동 여부와 Play Console 권한·**광고 포함 여부(`Ads = Yes`)**·**데이터 보안(Data Safety)** 양식 최신화 일치 확인
  - 외부 공개 개인정보처리방침 URL과 앱 내 `privacy_policy.txt`(한·영) 최신성 및 내용 일치 확인
  - GitHub Actions 저장소 Variables(`ADMOB_APP_ID`, `ADMOB_BANNER_AD_UNIT_ID`) 설정 및 AdMob 콘솔 GDPR 메시지·`app-ads.txt` 게시 상태 확인
  - `Google Play Internal Upload` 완료 후 내부 테스트 트랙 표시 및 `com.imeanttobe.wol` 실기기 설치를 확인하고 실제 LAN WoL 송신, 즐겨찾기 저장·재전송, 기존 설치 버전 업데이트 후 데이터 유지를 검증한 뒤 Draft Release를 발행함
  - 정식 출시(프로덕션)는 내부 테스트에서 검증한 동일 번들을 Play Console에서 승격해 운영함
