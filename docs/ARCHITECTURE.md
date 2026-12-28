# 아키텍처 가이드
이 문서는 `imtwol` Android 프로젝트 기술 아키텍처의 단일 진입점이며, 핵심 불변조건과 세부 아키텍처 문서의 읽기 경로를 정의함.

## 기술 개요
프로젝트는 멀티 모듈 Clean Architecture와 단일 `UiState` 기반 MVI + UDF를 중심으로 구성함.
- **아키텍처 패턴**: Clean Architecture + 멀티 모듈 (`:app`, `:feature`, `:domain`, `:data`, 필요 시 `:common`)
- **UI 패턴**: 전통적 단일 `data class UiState` 통째 갱신 기반 MVI + UDF(단방향 데이터 흐름)
- **UI 프레임워크**: Android(`minSdk = 30`), Kotlin, Jetpack Compose, Material 3
- **네비게이션**: Jetpack Navigation 3 (`:app`에서 최상위 라우팅 조립, `:feature`는 네비게이션 비의존)
- **기본 패키지**: `com.imeanttobe.wol`
- **로컬 영속 저장소**: Typed `DataStore<T>` + `kotlinx.serialization` JSON `Serializer` (단일 `@Serializable` 루트 스냅샷 모델)
- **의존성 주입(DI)**: Hilt + KSP (`:app`, `:feature`, `:data`에 적용하며 `:domain`은 순수 JVM 유지를 위해 `javax.inject`만 허용)

## 핵심 불변조건
구현 편의나 코드량 축소를 이유로 아래 계층·상태 경계를 약화하지 않음.
- 의존성은 항상 바깥 계층(`:app`, `:feature`, `:data`)에서 안쪽 계층(`:domain`)으로만 향함.
- `:domain`은 순수 Kotlin 모듈로 유지하며 Android Framework, `:data`, `:feature`, `:app`에 의존하지 않음.
- `:feature`는 단일 기능 모듈로 모든 화면과 MVI를 관리하며 `:data`와 `:app`에 의존하지 않음.
- `:data`는 데이터 소스와 Repository 구현만 담당하며 `:feature`와 `:app`에 의존하지 않고 UI 정책을 포함하지 않음.
- `:common` 모듈은 둘 이상의 모듈에서 실제로 공유하는 플랫폼 독립 유틸리티가 필요할 때만 선택적으로 도입함.
- 각 화면의 지속 UI 상태는 단일 불변 `data class UiState` 하나로 소유하고 `copy()`를 통해 통째로 갱신함.
- `ViewModel`은 Android UI 컴포넌트나 네비게이션 API를 직접 호출하지 않고 일회성 작업은 `Effect`로 발행함.
- 로컬 영속 데이터(`favorites`, `histories`, `selectedFavoriteId`, `favoriteSortOrder`, `themeMode`, `목표`: `isAdEnabled`)는 단일 Typed `DataStore<T>`(JSON `Serializer`)의 `updateData` 블록으로 원자적으로 갱신하며, SQLite/Room이나 Protobuf 의존성을 도입하지 않음.
- 앱 다국어 리소스는 영어(`values/`)를 기본 폴백으로, 한국어(`values-ko/`)를 번역 리소스로 관리하며, 앱 언어 설정(`AppLanguage`)은 OS 앱별 언어 설정과 충돌을 막기 위해 `AppCompatDelegate`·OS `LocaleManager` 단일 원본으로 연동함.
- 허용 권한은 직접 선언 기준 현행 최소 범위(`INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_LOCAL_NETWORK`)로 제한함. (`목표`: 예약 기능 도입 시 `SCHEDULE_EXACT_ALARM`, `RECEIVE_BOOT_COMPLETED`, `POST_NOTIFICATIONS`를, 광고 표시 기능 도입 시 `com.google.android.gms.permission.AD_ID`를 추가하며 그 외 권한은 직접 선언하지 않음. `play-services-ads` 등 외부 의존성으로 병합되는 전이 권한은 구현 PR에서 `merged manifest`를 확인해 문서화·점검함.)
- **백그라운드 예약 실행 불변조건 (`목표`)**: 외부 스케줄링 라이브러리(`WorkManager` 등)를 도입하지 않고 Android `AlarmManager`(`SCHEDULE_EXACT_ALARM`, 부정확 알람 폴백 없음) + `BroadcastReceiver` + `goAsync()`(짧은 타임아웃 코루틴)에서 기존 `SendWakeOnLanUseCase`를 재사용하고 결과 알림 발송 및 다음 회차 알람 재등록을 수행함.
- **알림 및 딥링크 계층 경계 (`목표`)**: `:domain`은 순수 JVM 예약 모델·계산기·포트 인터페이스만 소유하고, 알림 표시와 `MainActivity` 딥링크 조립은 `:app` 경계에서 연결해 `:data` → `:app`/`:feature` 역의존을 금지함.
- **광고 및 동의 SDK 격리 불변조건 (`목표`)**: Google AdMob(`play-services-ads`)과 Google UMP(`user-messaging-platform`) 의존성, 매니페스트 `APPLICATION_ID`, `debug`(테스트 ID)/`release`(실제 ID) 분리 및 조건부 지연 초기화는 `:app`만 소유함. `:domain`·`:data`는 순수 설정값(`isAdEnabled: Boolean = true`)과 영속화만 담당하고, `:feature`는 광고·동의 SDK에 절대 의존하지 않으며 컴포저블 슬롯(`adBannerContent`)과 선택형 UMP 상태·콜백만 전달받음. `isAdEnabled = false`이거나 임시 모드(`TEMPORARY`)일 때는 `MobileAds` 초기화·`AdView` 생성 및 광고 요청 자체를 수행하지 않음.

## 세부 아키텍처 문서
상세 기술 계약은 `docs/architecture/` 하위 문서가 단일 원본으로 소유함.
- [module-system.md](architecture/module-system.md): 멀티 모듈 구성, 모듈별 책임, 허용·금지 의존성 및 현재 대비 `목표` 디렉터리 구조
- [mvi-ui.md](architecture/mvi-ui.md): 단일 `UiState` 기반 MVI + UDF 계약(`Intent`, `UiState`, `Effect`), `ViewModel`, `Screen`·`Content` 분리, 네비게이션 경계

## 작업별 필수 읽기 경로
코드 변경 전 이 문서와 함께 작업 종류에 해당하는 세부 문서를 반드시 확인함.
- **모듈 추가·분리 및 Gradle 의존성 변경**: [module-system.md](architecture/module-system.md)
- **도메인 모델·검증 로직·UseCase·Repository 인터페이스 변경**: [module-system.md](architecture/module-system.md), [기능 정책서](wiki.md)
- **UDP 송신·네트워크 상태·로컬 데이터 소스 변경**: [module-system.md](architecture/module-system.md), [기능 정책서](wiki.md)
- **백그라운드 예약·알람·알림·권한 변경**: [module-system.md](architecture/module-system.md), [기능 정책서](wiki.md), [favorite-add.md](screens/favorite-add.md), [main.md](screens/main.md)
- **광고·동의 SDK·배너 슬롯·권한 변경 (`목표`)**: [module-system.md](architecture/module-system.md), [기능 정책서](wiki.md), [main.md](screens/main.md), [UX 라이팅·국제화 컨벤션](conventions/ux-writing-i18n.md)
- **화면 UI·ViewModel·상태 전이·네비게이션 연결 변경**: [mvi-ui.md](architecture/mvi-ui.md), 관련 `docs/screens/*.md`, [디자인·색상 컨벤션](conventions/design.md), [UX 라이팅·국제화 컨벤션](conventions/ux-writing-i18n.md)

## 현재 구조와 목표 구조 해석
저장소가 초기 부트스트랩에서 단계적으로 전환되는 동안 현재 코드와 `목표` 구조를 구분해 해석함.
- 현재 저장소는 `:app`, `:feature`, `:domain`, `:data` 모듈과 `:app` OS 스플래시 진입(`MainActivity`) 및 최상위 네비게이션(`navigation/`)·`:feature` 공용 UI 기반(`theme/`, `component/`, `common/`)·초기 선로드 및 저장소 손상 복구(`splash/`)·메인 셸 및 연결·기록·설정 탭(`main/`)·즐겨찾기 추가/수정 화면(`favoriteadd/`)이 구성된 상태이며, 선택 모듈 `:common`과 백그라운드 예약 관련 구성 요소(`:app/notification/`, `:domain` 예약 모델·포트·UseCase, `:data/schedule/` 등) 및 광고·동의 연동 구성 요소(`:app/ads/` 등)가 `목표` 구조를 정의함.
- 목표 모듈이 아직 분리되지 않았다는 사실만으로 문서 불일치로 판단하지 않되, 신규 기능·모듈 구현 시 목표 경계를 준수함.
- 본 문서와 세부 문서의 코드 조각은 핵심 계약을 설명하기 위한 개념 예시이며 `package`, `import`, 보일러플레이트는 생략함.
