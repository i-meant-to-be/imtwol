# 모듈 시스템과 프로젝트 구조
이 문서는 [아키텍처 가이드](../ARCHITECTURE.md)가 편입한 상세 계약으로, 각 Gradle 모듈의 책임, 의존성 규칙 및 `목표` 프로젝트 구조를 정의함.

## 모듈 구성 및 책임
앱의 기능 범위가 명확하고 추가 화면 확장 가능성이 낮으므로 기능 계층을 여러 모듈로 쪼개지 않고 단일 `:feature` 모듈로 운영하는 실용적 멀티 모듈 구조를 `목표`로 함.
- **`:app`**: Android 애플리케이션 진입점이자 조립 루트(Composition Root)임. `Application`, `AndroidManifest.xml`, `MainActivity`, 의존성 조립(DI 바인딩 연결), 최상위 화면 네비게이션 연결을 소유함.
- **`:feature`**: 단일 기능 모듈로 [스플래시](../screens/splash.md), [메인](../screens/main.md), [즐겨찾기 추가](../screens/favorite-add.md) 등 모든 화면의 MVI(`Contract`, `ViewModel`), Compose `Screen`·`Content`, 전용 UI 컴포넌트와 테마를 소유함.
- **`:domain`**: 순수 Kotlin(JVM) 모듈임. 도메인 모델, MAC 정규화·포트 및 주소 검증 규칙, Repository 인터페이스, UseCase, UI와 무관한 도메인 결과·오류 모델을 소유함.
- **`:data`**: 외부 통신 및 로컬 데이터 접근 구현을 소유함. UDP 매직 패킷 송신 데이터 소스, 네트워크 연결 상태 조회, Typed `DataStore<T>`(JSON `Serializer`) 로컬 저장소 및 `:domain`의 Repository 구현체를 담당함.
- **`:common` (선택 사항)**: 둘 이상의 모듈에서 실제로 함께 사용하는 플랫폼 독립 공통 유틸리티나 기반 모델이 생길 때만 추가함. 단일 모듈에서만 쓰는 코드를 모아두는 용도로 미리 생성하지 않음.

## 의존성 방향과 경계
모든 의존성은 안쪽 도메인 계층을 향하며 순환 참조와 계층 우회를 금지함.
```mermaid
flowchart TD
    APP[":app"] --> FEAT[":feature"]
    APP --> DATA[":data"]
    APP --> DOM[":domain"]
    FEAT --> DOM
    DATA --> DOM
    APP -. "선택 도입 시" .-> COM[":common"]
    FEAT -. "선택 도입 시" .-> COM
    DATA -. "선택 도입 시" .-> COM
    DOM -. "선택 도입 시" .-> COM
```
- **허용 의존성**:
  - `:app` → `:feature`, `:data`, `:domain` (및 도입 시 `:common`): 앱 루트 네비게이션 조립과 의존성 바인딩 연결 목적에 한함. `:app`에서 Repository 구현체를 직접 호출해 비즈니스 로직을 수행하지 않음.
  - `:feature` → `:domain` (및 도입 시 `:common`): UseCase, 도메인 모델, 검증 규칙 호출 목적임.
  - `:data` → `:domain` (및 도입 시 `:common`): Repository 인터페이스 구현과 도메인 모델·오류 변환 목적임.
- **금지 의존성**:
  - `:feature` → `:data`, `:app` 금지 (UI 계층이 데이터 소스 구현이나 앱 진입점을 직접 참조하지 않음)
  - `:data` → `:feature`, `:app` 금지 (데이터 계층이 UI 상태나 화면 정책을 알지 못함)
  - `:domain` → Android Framework, `:data`, `:feature`, `:app` 금지
  - 별도 `:navigation` 전용 모듈이나 `:feature:*` 다중 분할 모듈의 임의 도입 금지

## 현재 상태와 목표 프로젝트 구조
현재 `settings.gradle.kts`는 `:app`, `:feature`, `:domain`, `:data` 모듈을 포함하며, 선택 모듈인 `:common`과 미구현 패키지는 아래 `목표` 구조에 맞춰 배치함.
```text
imtwol/
├── buildSrc/
│   └── src/main/kotlin/com/imeanttobe/wol/config/
│       └── BuildConfig.kt               # SDK·JVM·애플리케이션 ID·버전 단일 기준점
├── gradle/
│   └── libs.versions.toml
├── app/                                 # Android 진입점 및 Composition Root
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── res/
│       │   ├── drawable/                # 적응형 런처 레이어 및 단색 OS 스플래시 아이콘(`ic_splash_icon.xml`)
│       │   ├── values/                  # 기본(영어) 문자열·색상·테마(`Theme.Imtwol`, `Theme.Imtwol.Starting`) 리소스
│       │   ├── values-night/            # 다크 모드 테마 및 스플래시 아이콘 색상 리소스
│       │   ├── values-ko/               # 한국어 문자열 리소스
│       │   └── xml/locales_config.xml   # OS 앱별 언어 지원 목록(en, ko)
│       └── java/com/imeanttobe/wol/
│           ├── ImtwolApplication.kt
│           ├── MainActivity.kt
│           ├── MainViewModel.kt
│           ├── navigation/              # 최상위 화면 라우팅 연결 (ImtwolRoute, ImtwolNavDisplay)
│           └── di/                      # 목표: 모듈 간 의존성 바인딩 조립
├── feature/                             # 모든 화면 UI 및 MVI 관리 단일 기능 모듈
│   └── src/main/
│       ├── res/
│       │   ├── drawable/                # Material Symbols Rounded 24dp Vector Drawable 및 앱 심볼 (ic_*.xml)
│       │   ├── raw/                     # 기본(영어) 장문 가이드·개인정보처리방침 및 오픈소스 고지 문서
│       │   ├── raw-ko/                  # 한국어 장문 가이드·개인정보처리방침 문서
│       │   ├── values/                  # 기본(영어) 공용 UI·안내 문자열 리소스
│       │   └── values-ko/               # 한국어 공용 UI·안내 문자열 리소스
│       └── java/com/imeanttobe/wol/feature/
│           ├── theme/                   # ImtwolColors 자체 팔레트, Material 3 브리지, Type, Theme (ThemeMode 연동)
│           ├── common/                  # UiText, 도메인 표시 포맷터 및 사용자 안내 문구 매퍼
│           ├── component/               # 공용 UI 컴포넌트 (WolTargetInputForm 등)
│           ├── splash/                  # SplashContract, SplashViewModel, SplashScreen(SplashContent: 영구 손상 복구 UI)
│           ├── main/                    # Main 셸 및 연결·기록·설정 탭
│           └── favoriteadd/             # FavoriteAddContract, FavoriteAddViewModel, FavoriteAddScreen
├── domain/                              # 순수 Kotlin 도메인 규칙 및 인터페이스
│   └── src/main/kotlin/com/imeanttobe/wol/domain/
│       ├── model/                       # 도메인 모델 및 오류·결과 타입
│       ├── validator/                   # MAC·주소·포트 정규화 및 검증 규칙
│       ├── repository/                  # Repository 인터페이스
│       └── usecase/                     # 도메인 UseCase
├── data/                                # UDP·네트워크·로컬·백업 데이터 소스 및 Repository 구현
│   └── src/main/java/com/imeanttobe/wol/data/
│       ├── backup/                      # 즐겨찾기 JSON 백업 코덱 및 SAF ContentResolver 스트림 게이트웨이
│       ├── network/                     # UDP 매직 패킷 송신 및 네트워크 상태 확인
│       ├── local/                       # Typed DataStore<T>, JSON Serializer, 로컬 모델
│       ├── locale/                      # AppCompat 기반 앱별 언어 플랫폼 어댑터
│       ├── repository/                  # Repository 구현체 및 매퍼 (WoL·저장소·백업·언어)
│       └── di/                          # Hilt DI 바인딩 모듈
└── common/                              # 목표(선택): 다중 모듈 공유 유틸리티 발생 시에만 추가
```
- `:app`의 초기 `ui/theme/` 테마 코드는 `:feature`의 `theme/` 패키지로 이전을 완료했음.
- **라이브러리 모듈 매니페스트 관리**: Android Library 모듈은 `build.gradle.kts`의 `namespace`만으로 빌드되므로, 별도 컴포넌트나 권한 선언이 없는 모듈(`:feature` 등)은 빈 `AndroidManifest.xml`을 두지 않고 `:app`에서 중앙 관리함. 단, `:data`처럼 권한이 필요한 Android API를 직접 호출해 모듈 단독 Lint(`MissingPermission`) 통과가 필요한 모듈에 한해 최소 권한 매니페스트를 유지함.
- `settings.gradle.kts`에 모듈이 실제 추가·변경되면 본 문서의 현재 상태 설명도 함께 갱신함.
- 새 모듈에 기존 명령에 포함되지 않는 실행 대상 테스트가 있으면 [AGENTS.md](../../AGENTS.md) 검증 기준의 동기화 규칙에 따라 관련 문서와 CI 명령을 함께 갱신함.

## 로컬 영속 저장소 계약
`:data` 모듈은 Protobuf와 SQLite 없이 Jetpack DataStore의 커스텀 `Serializer<T>`와 `kotlinx.serialization` JSON을 조합해 영속 데이터를 관리함.
- **단일 루트 스냅샷 모델**: `favorites`(최대 30개), `histories`(최대 100개), `selectedFavoriteId`, `favoriteSortOrder`, `themeMode`를 하나의 `@Serializable` 데이터 모델로 저장함. 개수 상한·중복 병합·FIFO 정리 규칙은 [기능 정책서](../wiki.md)를 따름.
- **원자적 갱신**: 즐겨찾기 추가·삭제와 `selectedFavoriteId`·`histories` 동시 변경은 `dataStore.updateData { ... }` 단일 블록 안에서 원자적으로 처리해 상태 불일치를 방지함.
- **하위 호환성**: JSON 설정에 `ignoreUnknownKeys = true`를 적용하고 신규 필드는 항상 기본값을 부여해 별도 마이그레이션 없이 스키마 확장을 지원함.
- **손상 감지 및 폴백 연계**: JSON 역직렬화 실패 시 `Serializer.readFrom()`에서 `CorruptionException`을 전파하여 [스플래시 화면](../screens/splash.md)의 초기화 복구 및 인메모리 임시 모드 분기와 연결함.
- **의존성 경계**: 직렬화 모델(`@Serializable`), `DataStore`·SAF `ContentResolver` 접근 및 직렬화용 R8 consumer 규칙(`data/consumer-rules.pro`, `local/` 및 `backup/` 패키지)은 `:data` 내부에만 격리하며 `:domain`, `:feature`, `:app`의 규칙 파일로 유출하지 않음.
- **앱 언어 설정 분리**: `AppLanguage`(`SYSTEM`, `KOREAN`, `ENGLISH`)는 OS 앱별 언어 설정과의 이중 원본 충돌을 막고 저장소 손상·임시 모드에서도 독립 동작하도록 `DataStore` 스냅샷에 중복 저장하지 않으며, AndroidX `AppCompatDelegate`와 OS `LocaleManager`(API 33+)를 단일 원본으로 연동하는 `AppLanguageRepository`로 관리함. 세부 문구·문자열·로케일 규칙은 [UX 라이팅·국제화 컨벤션](../conventions/ux-writing-i18n.md)을 따름.

## 의존성 관리와 DI 구성
모듈 간 DI 바인딩과 Gradle 의존성 카탈로그를 일관된 기준으로 관리함.
- **Hilt 적용 범위**: `:app`, `:feature`, `:data` 모듈에 Hilt와 KSP를 적용해 의존성을 조립하며, `:feature`는 `hilt-lifecycle-viewmodel-compose`로 Compose ViewModel 주입을 연결함.
- **`:domain` 순수성 유지**: `:domain` 모듈은 Android 및 Hilt 런타임에 의존하지 않으며, 생성자 주입 표기가 필요할 때만 순수 JVM 어노테이션인 `javax.inject`를 사용함.
- **Version Catalog 작성 규칙**: `gradle/libs.versions.toml`의 `[versions]`, `[libraries]`, `[plugins]` 각 섹션에는 공통 세부 그룹명(`# Build`, `# AndroidX`, `# Compose`, `# Navigation`, `# Coroutines`, `# Serialization`, `# DataStore`, `# Hilt`, `# Test` 등)을 주석으로 표기하고 각 그룹 사이에 빈 줄을 한 줄씩 두어 구분함.
