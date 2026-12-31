# 모듈 시스템과 프로젝트 구조
이 문서는 [아키텍처 가이드](../ARCHITECTURE.md)가 편입한 상세 계약으로, 각 Gradle 모듈의 책임, 의존성 규칙 및 `목표` 프로젝트 구조를 정의함.

## 모듈 구성 및 책임
앱의 기능 범위가 명확하고 추가 화면 확장 가능성이 낮으므로 기능 계층을 여러 모듈로 쪼개지 않고 단일 `:feature` 모듈로 운영하는 실용적 멀티 모듈 구조를 `목표`로 함.
- **`:app`**: Android 애플리케이션 진입점이자 조립 루트(Composition Root)임. `Application`, `AndroidManifest.xml`, `MainActivity`, 의존성 조립(DI 바인딩 연결), 최상위 화면 네비게이션, 예약 권한·리시버 매니페스트 등록, 결과 알림 채널·`ScheduleNotificationGateway` 구현 및 알림 탭 `기록` 탭 딥링크 연결을 소유함. Google AdMob·UMP SDK, 동의 흐름, 광고 초기화·배너 및 상태/콜백 주입을 소유함.
- **`:feature`**: 단일 기능 모듈로 [스플래시](../screens/splash.md), [메인](../screens/main.md), [즐겨찾기 추가](../screens/favorite-add.md) 등 모든 화면의 MVI(`Contract`, `ViewModel`), Compose `Screen`·`Content`, 전용 UI 컴포넌트와 테마를 소유함. 광고 영역과 옵션은 `:app`이 전달하는 슬롯과 콜백으로 구성함.
- **`:domain`**: 순수 Kotlin(JVM) 모듈임. 도메인 모델, MAC 정규화·포트 및 주소 검증 규칙, Repository 인터페이스, UseCase, UI와 무관한 도메인 결과·오류 모델을 소유함. (`목표`: 즐겨찾기 예약 모델·다음 실행 시각 계산기·스케줄러/알림 포트 인터페이스·예약 실행 및 재동기화 UseCase.)
- **`:data`**: 외부 통신 및 로컬 데이터 접근 구현을 소유함. UDP 매직 패킷 송신 데이터 소스, 네트워크 연결 상태 조회, Typed `DataStore<T>`(JSON `Serializer`) 로컬 저장소, 즐겨찾기 JSON 백업 v2 코덱 및 `:domain`의 Repository 구현체를 담당함. (`목표`: `AlarmManager` 기반 스케줄러 구현, 알람·재동기화 리시버, 스냅샷 예약 필드.)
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
  - `:feature`·`:data`·`:domain` → Google AdMob / UMP SDK 의존 금지 (`:app` 단독 소유)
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
│       │   ├── drawable/                # 적응형 런처 레이어, 단색 OS 스플래시 아이콘(`ic_splash_icon.xml`) 및 알림 아이콘(`ic_notification_wol.xml`)
│       │   ├── values/                  # 기본(영어) 문자열·색상·테마(`Theme.Imtwol`, `Theme.Imtwol.Starting`) 리소스
│       │   ├── values-night/            # 다크 모드 테마 및 스플래시 아이콘 색상 리소스
│       │   ├── values-ko/               # 한국어 문자열 리소스
│       │   └── xml/locales_config.xml   # OS 앱별 언어 지원 목록(en, ko)
│       └── java/com/imeanttobe/wol/
│           ├── ImtwolApplication.kt
│           ├── MainActivity.kt          # singleTop·onNewIntent로 알림 탭 시 기록 탭(최근 기록 뷰) 전환
│           ├── MainViewModel.kt
│           ├── navigation/              # 최상위 화면 라우팅 연결 (ImtwolRoute, ImtwolNavDisplay)
│           ├── notification/            # wol_schedule_result 단일 채널·ScheduleNotificationGateway 구현
│           ├── ad/                      # AdMob 지연 초기화·적응형 배너 및 UMP 동의 관리자
│           └── di/                      # 모듈 간 의존성 바인딩 조립 (NotificationModule)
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
│       ├── model/                       # 도메인 모델 및 오류·결과 타입 (목표: FavoriteSchedule, Favorite.schedule)
│       ├── validator/                   # MAC·주소·포트 정규화·검증 (목표: 예약 검증·다음 실행 시각 계산기)
│       ├── repository/                  # Repository·포트 인터페이스 (목표: FavoriteScheduleScheduler, ScheduleNotificationGateway)
│       └── usecase/                     # 도메인 UseCase (목표: ExecuteScheduledWakeOnLanUseCase, SyncFavoriteSchedulesUseCase)
├── data/                                # UDP·네트워크·로컬·백업·예약(목표) 데이터 소스 및 Repository 구현
│   └── src/main/java/com/imeanttobe/wol/data/
│       ├── backup/                      # 즐겨찾기 JSON 백업 v2 코덱 및 SAF 게이트웨이
│       ├── network/                     # UDP 매직 패킷 송신 및 네트워크 상태 확인
│       ├── local/                       # Typed DataStore<T>, JSON Serializer, 로컬 모델(목표: LocalFavoriteSchedule)
│       ├── locale/                      # AppCompat 기반 앱별 언어 플랫폼 어댑터
│       ├── schedule/                    # 목표: AlarmManager 스케줄러·알람/재동기화 리시버(goAsync)
│       ├── repository/                  # Repository 구현체 및 매퍼 (WoL·저장소·백업·언어)
│       └── di/                          # Hilt DI 바인딩 모듈
└── common/                              # 목표(선택): 다중 모듈 공유 유틸리티 발생 시에만 추가
```
- `:app`의 초기 `ui/theme/` 테마 코드는 `:feature`의 `theme/` 패키지로 이전을 완료했음.
- **라이브러리 모듈 매니페스트 관리**: Android Library 모듈은 `build.gradle.kts`의 `namespace`만으로 빌드되므로, 별도 컴포넌트나 권한 선언이 없는 모듈(`:feature` 등)은 빈 `AndroidManifest.xml`을 두지 않고 `:app`에서 중앙 관리함. 단, `:data`처럼 권한이 필요한 Android API를 직접 호출해 모듈 단독 Lint(`MissingPermission`) 통과가 필요한 모듈에 한해 최소 권한 매니페스트를 유지함. (`목표`: 예약 구현 시 `:data` 매니페스트에 `SCHEDULE_EXACT_ALARM` 추가.)
- `settings.gradle.kts`에 모듈이 실제 추가·변경되면 본 문서의 현재 상태 설명도 함께 갱신함.
- 새 모듈에 기존 명령에 포함되지 않는 실행 대상 테스트가 있으면 [AGENTS.md](../../AGENTS.md) 검증 기준의 동기화 규칙에 따라 관련 문서와 CI 명령을 함께 갱신함.

## 로컬 영속 저장소 계약
`:data` 모듈은 Protobuf와 SQLite 없이 Jetpack DataStore의 커스텀 `Serializer<T>`와 `kotlinx.serialization` JSON을 조합해 영속 데이터를 관리함.
- **단일 루트 스냅샷 모델**: `favorites`(최대 30개), `histories`(최대 100개), `selectedFavoriteId`, `favoriteSortOrder`, `themeMode`, `isAdEnabled: Boolean = true`를 하나의 `@Serializable` 데이터 모델로 저장함. 개수 상한·중복 병합·FIFO 정리 규칙은 [기능 정책서](../wiki.md)를 따름.
- **원자적 갱신**: 즐겨찾기 추가·삭제와 `selectedFavoriteId`·`histories` 동시 변경은 `dataStore.updateData { ... }` 단일 블록 안에서 원자적으로 처리해 상태 불일치를 방지함.
- **하위 호환성**: JSON 설정에 `ignoreUnknownKeys = true`를 적용하고 신규 필드는 항상 기본값을 부여해 별도 마이그레이션 없이 스키마 확장을 지원함.
- **손상 감지 및 폴백 연계**: JSON 역직렬화 실패 시 `Serializer.readFrom()`에서 `CorruptionException`을 전파하여 [스플래시 화면](../screens/splash.md)의 초기화 복구 및 인메모리 임시 모드 분기와 연결함.
- **의존성 경계**: 직렬화 모델(`@Serializable`), `DataStore`·SAF `ContentResolver` 접근 및 직렬화용 R8 consumer 규칙(`data/consumer-rules.pro`, `local/` 및 `backup/` 패키지)은 `:data` 내부에만 격리하며 `:domain`, `:feature`, `:app`의 규칙 파일로 유출하지 않음.
- **앱 언어 설정 분리**: `AppLanguage`(`SYSTEM`, `KOREAN`, `ENGLISH`)는 OS 앱별 언어 설정과의 이중 원본 충돌을 막고 저장소 손상·임시 모드에서도 독립 동작하도록 `DataStore` 스냅샷에 중복 저장하지 않으며, AndroidX `AppCompatDelegate`와 OS `LocaleManager`(API 33+)를 단일 원본으로 연동하는 `AppLanguageRepository`로 관리함. 세부 문구·문자열·로케일 규칙은 [UX 라이팅·국제화 컨벤션](../conventions/ux-writing-i18n.md)을 따름.
- **예약 필드 하위 호환 및 저장소 폴백 (`목표`)**: `LocalFavorite`에 기본값이 `null`인 선택적 `schedule`(`LocalFavoriteSchedule? = null`)을 추가하고 `ignoreUnknownKeys = true`를 유지해 별도 마이그레이션 없이 기존 스냅샷과 호환함. 임시 모드 진입 시 기존 기기 등록 알람을 변경·삭제하지 않으며, `초기화 후 시작` 시 등록된 모든 알람을 일괄 해제함(API 34+는 `AlarmManager.cancelAll()`, API 30–33은 메인 스냅샷 밖 경량 레지스트리에 보관된 등록 알람 식별자 집합을 순회해 해제).
- **광고 설정 필드 하위 호환**을 위해 `LocalWolSnapshot`에 기본값이 `true`인 `isAdEnabled: Boolean = true`를 추가하고 `ignoreUnknownKeys = true`를 유지해 별도 마이그레이션 없이 기존 스냅샷과 호환함.

## 백그라운드 예약·알림 계약 (목표)
정확한 알람 실행과 결과 알림의 모듈별 기술 계약을 정의함. 도메인 정책은 [기능 정책서](../wiki.md#즐겨찾기-예약-전송-목표)를 따름.
- **`:domain` 예약 모델·계산·포트**: `FavoriteSchedule(enabled, hour, minute, daysOfWeek)`은 `java.time.DayOfWeek` 기반 순수 JVM 모델로 두고, 유효성 검증 및 다음 실행 시각 계산기는 `ZonedDateTime`·`ZoneId`로 구현함. 포트 인터페이스 `FavoriteScheduleScheduler`(권한 확인, 단건 등록·해제, 전체 재동기화, 일괄 해제)와 `ScheduleNotificationGateway`(성공·실패 결과 알림)만 소유함.
- **`:domain` UseCase 연계 및 stale 가드**:
  - `ExecuteScheduledWakeOnLanUseCase`는 먼저 `readSnapshot()`으로 대상 즐겨찾기 존재, `schedule?.enabled == true`, 저장소 정상 여부를 확인하고 손상·불일치 상태면 무음 중단 및 해당 알람을 해제하며, 일시적 I/O 실패 시에는 알람을 유지한 채 무음 중단함. 조건 충족 시 `SendWakeOnLanUseCase(target, alias)`(`saveToFavorite = false`)를 호출해 최근 기록 저장과 `lastUsedAtEpochMillis` 갱신을 재사용한 뒤, `CancellationException`을 제외한 송신·알림 오류 여부와 무관하게 다음 회차 알람 재등록을 보장함.
  - `SyncFavoriteSchedulesUseCase`는 재부팅·시각/시간대 변경·앱 업데이트·권한 재허용 시 활성 예약을 전체 재등록함.
  - 기존 UseCase별 동기화 계약은 `AddFavoriteUseCase`(입력 `schedule`로 덮어쓰고 OFF 저장 시 기존 예약 해제 + 알람 동기화), `PromoteHistoryToFavoriteUseCase`·`SendWakeOnLanUseCase(saveToFavorite = true)`(기존 `schedule` 보존), `UpdateFavoriteUseCase`(변경 반영 + 알람 동기화), `DeleteFavoriteUseCase`(해당 알람 해제), `RestoreFavoriteUseCase`(원본 `schedule` 복원 + 활성·권한 허용 시 재등록), `ResetStorageUseCase`(등록된 모든 알람 일괄 해제)로 분리함.
- **`:data` 알람 스케줄러·리시버**: `FavoriteScheduleScheduler` 구현체는 API 31+에서 `canScheduleExactAlarms()`를 확인(API 30은 별도 권한 없이 허용)하고 `AlarmManager.setExactAndAllowWhileIdle`만 사용함(부정확 알람 폴백 없음). `PendingIntent`는 `favorite.id`별 고유 `Intent` 식별자(또는 경량 레지스트리에 기록한 안정적 요청 코드)를 사용해 `hashCode()` 충돌을 방지하고, 메인 DataStore 손상(`CorruptionException`) 시에도 API 30–33에서 `초기화 후 시작`이 가능하도록 메인 스냅샷 밖 `SharedPreferences` 등 경량 레지스트리에 활성 알람 ID/요청 코드 집합을 함께 유지함(API 34+는 `AlarmManager.cancelAll()` 병행). `ScheduledWolAlarmReceiver`와 `ScheduleResyncReceiver`는 `@AndroidEntryPoint`와 `goAsync()`(짧은 타임아웃 코루틴)를 사용하고 `finally` 블록에서 `pendingResult.finish()`를 보장함.
- **`:app` 매니페스트·알림·딥링크**: `AndroidManifest.xml`에 `SCHEDULE_EXACT_ALARM`, `RECEIVE_BOOT_COMPLETED`, `POST_NOTIFICATIONS` 권한과 `ScheduledWolAlarmReceiver`(`android:exported="false"`), `ScheduleResyncReceiver`(`android:exported="false"`, 보호된 시스템 브로드캐스트 인텐트 필터: `android.intent.action.BOOT_COMPLETED`, `android.intent.action.TIME_SET`, `android.intent.action.TIMEZONE_CHANGED`, `android.intent.action.MY_PACKAGE_REPLACED`, `android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED`)를 선언함. `ScheduleNotificationGateway` 구현체는 앱 시작 또는 알림 발송 전 단일 채널(`wol_schedule_result`, `IMPORTANCE_DEFAULT`)을 멱등 생성하고, `favorite.id`별 `(tag, id)` 알림 식별자와 `:app`·`:feature`(`WolMessageMapper`) 다국어 문자열 리소스를 사용하며 `POST_NOTIFICATIONS` 미허용 시 무음 생략함. 알림 탭 인텐트는 `MainActivity`(`launchMode="singleTop"`)의 cold-start(`intent`)와 warm-start(`onNewIntent`) 모두에서 처리해 `FavoriteAddScreen` 등 상위 백스택을 정리하고 메인 `기록` 탭(`최근 기록` 뷰)으로 전환함.

## 즐겨찾기 JSON 백업 v2 계약
파일 형식과 가져온 예약의 저장 및 결과 전달 책임을 구분함. 사용자 동작은 [기능 정책서](../wiki.md#즐겨찾기)와 [메인 화면](../screens/main.md)을 따름.
- **`:data` 파일 형식**: `FavoriteBackupJsonCodec`은 `CURRENT_SCHEMA_VERSION = 2`, `MIN_SUPPORTED_SCHEMA_VERSION = 1`을 사용함. v1과 v2의 `schedule` 누락·`null`은 예약 미설정으로 읽으며, 현재 버전보다 높은 파일은 `UnsupportedSchemaVersion`으로 거부함. `daysOfWeek`는 ISO 요일명 배열(예: `["MONDAY", "WEDNESDAY"]`)로 기록함.
- **`:data` 예약 검증**: JSON 필드 타입과 요일명을 확인한 뒤 중복 요일은 집합으로 정규화하고 `FavoriteScheduleValidator`로 원래 활성 여부, 시각, 요일을 검증함. 올바른 예약은 `BackupFavoriteEntry.Parsed`에 담고, 잘못된 예약이 있는 항목은 `Malformed`로 전달함.
- **`:domain` 병합**: `ImportFavoritesUseCase`는 정상 항목만 병합하고 새로 저장하는 예약을 비활성화함. 불러오기 중 알람 변경은 발생하지 않으며, 예약을 켜서 저장할 때 기존 편집 경로에서 알람을 등록함.
- **`:feature` 결과 안내**: `FavoriteBackupMessageMapper`는 실제 저장된 항목 중 가져오기 전 활성 예약이 있었는지를 담은 `FavoriteImportSummary`를 사용해 결과 스낵바를 구성함.

## 광고 및 동의 SDK 격리 계약
광고 설정과 슬롯을 제공하며 Google AdMob과 Google UMP SDK를 `:app`에 격리함. 정책과 화면 동작은 [기능 정책서](../wiki.md)와 [메인 화면](../screens/main.md)을 따름.
- **`:domain`·`:data` 순수 설정 소유**: `:domain`과 `:data`는 광고·동의 SDK에 의존하지 않고 순수 설정값(`isAdEnabled: Boolean = true`)의 상태 관리와 `LocalWolSnapshot` 영속화만 담당함.
- **`:feature` 슬롯·콜백 경계**: `:feature`는 AdMob·UMP SDK나 관련 타입을 참조하지 않으며, `:app`이 최상위 조립 지점에서 전달하는 컴포저블 슬롯(`adBannerContent`)과 선택형 UMP 상태·콜백(개인정보 옵션 노출 여부 및 양식 열기 콜백)만 받아 `연결`·`설정` 탭을 렌더링함.
- **광고 설정 관찰**은 영구 저장소 읽기에 실패하면 마지막 정상 스냅샷(없으면 기본값)을 유지한 채 메모리상의 광고 값만 꺼짐으로 전달함. 이후 정상 읽기나 쓰기가 성공하면 관찰을 재개해 저장된 값을 다시 적용함. 연결 화면과 설정 화면은 첫 스냅샷과 저장 모드가 도착하기 전에도 기본값을 꺼짐으로 둠.
- **`:app` 빌드 설정**은 `play-services-ads`와 `user-messaging-platform` 명시 의존성, 매니페스트의 `APPLICATION_ID`, `BuildConfig`의 배너 광고 단위 ID를 소유함. 디버그에는 Google 테스트 ID를 고정하고 릴리스에는 [배포 절차](../workflows/release.md)에 따라 AGP Variant API로 값을 지연 주입함. 병합 매니페스트에 SDK의 `MobileAdsInitProvider`, `com.google.android.gms.permission.AD_ID`, `ACCESS_ADSERVICES_AD_ID`, `ACCESS_ADSERVICES_ATTRIBUTION`, `ACCESS_ADSERVICES_TOPICS`가 추가됨. 광고 SDK의 전이 의존성은 `WAKE_LOCK`과 `FOREGROUND_SERVICE`도 병합함. `DELAY_APP_MEASUREMENT_INIT`으로 시작 시 광고 측정을 지연함.
- **`:app` 실행 조건**은 `MainActivity`에서 `splashUiState.isReadyForMain`, `MainViewModel.isAdsAllowedByApp`(`isAdEnabled && StorageMode.PERSISTENT`), 계측 테스트 비활성 플래그(`!adsDisabledForInstrumentation`)를 모두 충족할 때 `AdConsentManager`로 UMP 동의 흐름을 실행함. `debug`·`release` 공통으로 `canRequestAds()`가 참일 때에만 `AdMobBanner` 슬롯을 구성해 `AdMobInitializer`가 프로세스당 한 번 백그라운드에서 초기화함. 초기화 실패 시 예외를 호출 화면으로 전파하지 않고 슬롯을 닫은 채 유지함. 광고 OFF·임시 모드 진입 시 `onAdsDisabled()`로 상태를 fail-closed 초기화하고, 이후 다시 켜면(`OFF → ON`) 동의 흐름을 1회 재실행함.
- **축소 빌드**에서는 AdMob이 가져오는 WorkManager의 Room 구현이 시작 시 리플렉션으로 호출하는 `WorkDatabase_Impl` 생성자를 `app/src/main/keepRules/admob.keep`에 보존함. 앱 예약 기능의 스케줄러는 이 전이 의존성을 사용하지 않음.
- **배너 표시와 해제**는 `AdMobBanner`가 담당함. 최초 로드에 성공하고 키보드가 닫혀 있을 때만 공간을 확보하며, 이후 자동 갱신 실패로 이미 표시된 배너를 접지 않음. 키보드가 열리면 뷰를 유지한 채 접고 일시 중지(`pause`)하며, 닫히면 다시 표시하고 재개(`resume`)함. 탭 전환 등으로 슬롯을 벗어나거나 동의 철회·광고 OFF로 슬롯 조건이 거짓이 되면 뷰를 해제(`destroy`)하고 복귀 시 새로 요청함.
- **UMP 동의와 개인정보 옵션**은 `AdConsentManager`와 `GoogleAdConsentSession`이 메인 스레드에서 관리함. 동의 정보 조회 실패 시 앱 핵심 WoL 기능을 차단하지 않고 캐시된 `canRequestAds()`·`isPrivacyOptionsRequired` 상태로 폴백하며, 현재 활성화 주기 내 반복 요청을 제한함. `isHostActive`는 종료·파괴 및 백그라운드(`STARTED` 미만) 여부를 확인하고, Activity 해제 시 `onHostDisposed()`로 세션 참조를 즉시 비워 누수를 방지하며, 요청 중 Activity가 비활성화되거나 동의 양식 표시가 실패(`FormError`)하면 구 세션에서 확정하지 않고 다음 활성 호스트에서 재시도함. `설정` 탭의 `광고 개인정보 옵션`은 광고 ON·정상 저장소·UMP `REQUIRED` 상태를 모두 충족할 때만 노출하고, 탭 시 `showPrivacyOptionsForm()`을 열어 종료 직후 광고 허용 여부와 옵션 노출 상태를 재반영함. 로컬 EEA 수동 검증은 `debug` 빌드 전용 Gradle 프로퍼티 `-PUMP_DEBUG_GEOGRAPHY_EEA=true`와 선택형 `-PUMP_DEBUG_TEST_DEVICE_HASHED_ID=<ID>`로 활성화하며 기본값은 비활성(`false` / `""`)이고 `release` 빌드에서는 항상 꺼짐.

## 의존성 관리와 DI 구성
모듈 간 DI 바인딩과 Gradle 의존성 카탈로그를 일관된 기준으로 관리함.
- **Hilt 적용 범위**: `:app`, `:feature`, `:data` 모듈에 Hilt와 KSP를 적용해 의존성을 조립하며, `:feature`는 `hilt-lifecycle-viewmodel-compose`로 Compose ViewModel 주입을 연결함.
- **`:domain` 순수성 유지**: `:domain` 모듈은 Android 및 Hilt 런타임에 의존하지 않으며, 생성자 주입 표기가 필요할 때만 순수 JVM 어노테이션인 `javax.inject`를 사용함.
- **Version Catalog 작성 규칙**: `gradle/libs.versions.toml`의 `[versions]`, `[libraries]`, `[plugins]` 각 섹션에는 공통 세부 그룹명(`# Build`, `# AndroidX`, `# Compose`, `# Navigation`, `# Coroutines`, `# Serialization`, `# DataStore`, `# Hilt`, `# Test` 등)을 주석으로 표기하고 각 그룹 사이에 빈 줄을 한 줄씩 두어 구분함.
