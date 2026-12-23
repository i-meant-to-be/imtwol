# AGENTS.md
이 문서는 `imtwol` 저장소의 서비스 개요, 문서 체계, 검증 기준 및 에이전트 작업·동기화 원칙을 정의함.

## 서비스 개요
`imtwol`(*I meant to wake (my desktop) on lan*)은 WoL을 위한 Android 앱임.
- Google Play 스토어 배포를 목표로 하며 단방향 매직 패킷 송신, 원탭 재전송, 즐겨찾기 및 최근 기록 관리에 집중함.
- 기술 환경은 Android(`com.imeanttobe.wol`, `minSdk = 30`), Kotlin, Jetpack Compose, Material 3, 멀티 모듈 + 단일 `UiState` 기반 MVI + UDF임.

## 문서 체계
제품 기획, 화면 설계, 기술 아키텍처, 작업 컨벤션과 워크플로는 다섯 계층으로 분리해 관리함.

### 기능 정책서
[wiki.md](docs/wiki.md)는 구현 기술과 무관한 순수 도메인·기능 정책을 소유함.
- 입력 검증·정규화, WoL 송신, 최근 기록·즐겨찾기, 상태 동기화, 저장소 오류 폴백 규칙을 정의함.
- 라이브러리, 클래스명, UI 위젯명 등 기술 종속 표현을 기재하지 않음.

### 화면 정의서
`docs/screens/*.md`는 화면별 UI 레이아웃, 컴포넌트 배치 근거, 인터랙션 흐름 및 구현 의도를 소유함.
- [splash.md](docs/screens/splash.md): 스플래시 화면 (로고, 로컬 저장소 선로드, 저장소 오류 폴백 흐름)
- [main.md](docs/screens/main.md): 메인 화면 (`연결`, `기록`, `설정` 하단 3탭 구조와 모드·인터랙션 설계)
- [favorite-add.md](docs/screens/favorite-add.md): 즐겨찾기 추가 화면 (단독 등록 및 기존 즐겨찾기 수정 겸용)

### 기술 아키텍처
[ARCHITECTURE.md](docs/ARCHITECTURE.md)는 기술 아키텍처의 단일 진입점이며 `docs/architecture/*.md` 상세 계약을 편입함.
- 핵심 불변조건과 작업별 필수 읽기 경로를 제공하며, 세부 모듈 경계([module-system.md](docs/architecture/module-system.md))와 MVI + UDF 규칙([mvi-ui.md](docs/architecture/mvi-ui.md))은 진입점을 통해 탐색함.

### 프로젝트 컨벤션
`docs/conventions/*.md`는 코드·문서·Git 작업 시 일관되게 지켜야 하는 공통 규칙을 소유함.
- [docs.md](docs/conventions/docs.md): 문서 작성 컨벤션 (Markdown 형식, 제목 요약·리스트 구조, 분량 제한, 소유권, 링크·갱신 규칙)
- [git.md](docs/conventions/git.md): Git·커밋·브랜치 컨벤션 (권한 경계, `{label}/#{issue}-{slug}` 브랜치, `label: message` 커밋, 파일 수 상한)
- [design.md](docs/conventions/design.md): 디자인·색상 컨벤션 (프로젝트 자체 라이트·다크 컬러 팔레트 `ImtwolColors`, 특수 조건 색상 규칙, 타이포그래피·아이콘·테마 규칙)
- [ux-writing-i18n.md](docs/conventions/ux-writing-i18n.md): UX 라이팅·국제화 컨벤션 (UX 라이팅 카피 작성 원칙·어투·CTA·오류 안내 기준과 언어별 단일 `strings.xml` 분리 배치·신규 언어 확장, 하드코딩 금지, `translatable="false"`, 포맷 지정자, 접근성·로케일·레이아웃 확장 기준)

### 에이전트 워크플로 및 스킬
`docs/workflows/*.md`와 `.agents/skills/*/SKILL.md`는 반복 실행하는 계획·아이콘 등록·리뷰·커밋·PR·릴리스 절차를 소유함.
- `imtwol-icon` ([icon.md](docs/workflows/icon.md)): 손그림 Figma 노드를 아이콘 테이블에 등록하고 Android Vector Drawable XML로 저장
- `imtwol-plan` ([plan.md](docs/workflows/plan.md)): 계획 모드 확인, `develop` 동기화·기능 브랜치 분기 및 배치 기반 구현 계획 수립
- `imtwol-code-review` ([code-review.md](docs/workflows/code-review.md)): PR·브랜치·작업 트리 diff 검토 및 로컬 리뷰 보고서 작성
- `imtwol-commit` ([commit.md](docs/workflows/commit.md)): 변경 분할, 파일 수 상한 점검 및 컨벤션 기반 커밋
- `imtwol-pull-request` ([pull-request.md](docs/workflows/pull-request.md)): 선행 리뷰, 검증, 본문 작성 및 승인 기반 `develop` 대상 PR 생성
- `imtwol-deploy` ([release.md](docs/workflows/release.md)): `BuildConfig.kt` 버전 확인, `develop → main` 배포 PR 준비, `main` 대상 격리 AAB 서명·Draft Release 및 Play 내부 테스트 자동 업로드·점검 절차

## 작업 및 문서 동기화 원칙
코드와 문서가 어긋나지 않도록 모든 작업 전후에 아래 규칙을 준수함.
- 코드 변경 전에 [wiki.md](docs/wiki.md), 관련 `docs/screens/*.md`, [ARCHITECTURE.md](docs/ARCHITECTURE.md)의 작업별 세부 문서, 적용 대상 `docs/conventions/*.md`를 먼저 확인함.
- 문서·템플릿·스킬을 작성하거나 수정할 때는 [docs.md](docs/conventions/docs.md)를, Git·커밋·PR 작업 시에는 [git.md](docs/conventions/git.md)와 해당 스킬 워크플로를 따름.
- 기능 정책 변경은 [wiki.md](docs/wiki.md)에, 화면 구성·UX 변경은 `docs/screens/*.md`에, 모듈·상태 관리 계약 변경은 [ARCHITECTURE.md](docs/ARCHITECTURE.md) 및 `docs/architecture/*.md`에 즉시 반영함.
- 앱 정책이나 기능이 변경·추가·삭제되어 스토어 안내 문구와 달라지면 [listing.md](store/google-play/listing.md)도 함께 갱신함.
- 정책·아키텍처 경계가 모호하거나 상위 계약과 충돌하면 임의로 추측해 구현하지 않고 중단 후 사용자에게 확인함.

## 검증 기준
변경 범위에 맞는 검증을 실행하고 실제 실행 결과만 정직하게 보고함.
- **포맷 검사**: `./gradlew spotlessCheck` (Kotlin 소스·`.gradle.kts` 대상, 생성 코드·`build/` 제외, [.editorconfig](.editorconfig) 기준)
- **포맷 자동 수정**: `./gradlew spotlessApply`
- **정적 분석 (Detekt)**: `./gradlew :domain:detektMain :domain:detektTest detektDebug detektDebugUnitTest detektDebugAndroidTest` (`:app`·`:feature`·`:domain`·`:data` 대상, HTML·SARIF 리포트 생성, [detekt.yml](detekt.yml) 기준)
- **단위 테스트**: `./gradlew :domain:test testDebugUnitTest`
- **Lint 검사**: `./gradlew lintDebug` (`:app`·`:feature` Slack Compose Lint 포함, [lint.xml](lint.xml) 기준)
- **디버그 빌드**: `./gradlew assembleDebug`
- **통합 검증 (PR 기준)**: `./gradlew spotlessCheck :domain:detektMain :domain:detektTest detektDebug detektDebugUnitTest detektDebugAndroidTest :domain:test testDebugUnitTest lintDebug assembleDebug`
- **선행 포맷 적용**: 코드·빌드 설정(`.kt`, `.gradle.kts`) 변경 후 정적 분석, 테스트, Lint, 빌드, 통합 검증 및 원격 CI(push·PR)를 실행하기 전에 반드시 `./gradlew spotlessApply`를 먼저 실행함. 단, 읽기 전용 검토(`imtwol-code-review` 등)에서는 파일을 변경하지 않고 `spotlessCheck`만 실행함.
- **계측 테스트**: `./gradlew :app:connectedDebugAndroidTest :feature:connectedDebugAndroidTest` (Windows: `.\gradlew.bat :app:connectedDebugAndroidTest :feature:connectedDebugAndroidTest`)
- **문서 전용 변경**: `git diff --check` 및 내부 상대 링크·컨벤션 점검
- 새 모듈 추가 시 실행 대상 테스트가 기존 명령(`testDebugUnitTest`, `connectedDebugAndroidTest` 등)에 포함되지 않으면 본 섹션과 `docs/workflows/*.md` 중 필요한 곳 및 [.github/workflows/ci.yml](.github/workflows/ci.yml)(계측 테스트 대상 모듈은 [.github/scripts/run-instrumented-tests.sh](.github/scripts/run-instrumented-tests.sh) 포함)에 구체적인 실행 명령을 함께 추가함.
- 실행하지 못한 검증은 통과로 적지 않으며 미실행 명령, 사유, 잔여 위험을 함께 보고함.

### 계측 테스트 로컬 재현 및 에뮬레이터 조건
CI와 동일한 조건으로 로컬(Windows 포함)에서 Android 계측 테스트를 재현하고 실패 진단 로그를 확인함.
- **에뮬레이터 기준 조건**: API 30 이상(`minSdk = 30`), CI 기준 단일 고정 이미지는 `system-images;android-35;aosp_atd;x86_64`, 하드웨어 프로필은 `pixel_6`, 기본 글꼴 배율(`1.0f`)을 사용하며 하드웨어 가속(Linux KVM, Windows WHPX 또는 Android Emulator Hypervisor Driver, macOS Hypervisor.framework)이 필요함.
- **Windows 로컬 준비 및 실행**: `sdkmanager "system-images;android-35;aosp_atd;x86_64" "emulator" "platform-tools"`로 이미지를 설치하고, `avdmanager create avd -n imtwol-api35-aosp-atd -k "system-images;android-35;aosp_atd;x86_64" -d pixel_6` 및 `emulator -avd imtwol-api35-aosp-atd -no-snapshot-save`(또는 Android Studio Device Manager)로 에뮬레이터를 부팅함.
- **대상 기기 확인 및 실행**: `adb devices`에서 에뮬레이터 또는 실기기가 `device` 상태인지 확인한 뒤(복수 기기 연결 시 PowerShell에서 `$env:ANDROID_SERIAL="emulator-5554"` 지정) `.\gradlew.bat :app:connectedDebugAndroidTest :feature:connectedDebugAndroidTest`를 실행함.
- **리포트 및 진단 로그 경로**: HTML 리포트는 `app/build/reports/androidTests/connected/debug/index.html`과 `feature/build/reports/androidTests/connected/debug/index.html`, XML 결과는 `*/build/outputs/androidTest-results/connected/`에 생성되며, 실패 시 `adb logcat -d -v threadtime '*:E' TestRunner:V AndroidRuntime:V`로 런타임 오류를 확인함.
