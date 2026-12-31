# 🐱 imtwol

> _I meant to wake (my desktop) on lan_ — 원탭으로 내 데스크톱을 깨우는 Android Wake-on-LAN 앱이에요.

`imtwol`은 자주 깨우는 PC나 홈 서버에 표준 WoL 매직 패킷을 빠르게 보낼 수 있도록 설계한 Android 앱 저장소예요.

복잡한 상태 감시나 계정 연동 대신 **최소 입력, 원탭 재전송, 즐겨찾기·최근 기록 관리, 기기 내부 전용 저장**에 집중해 매일 가볍게 쓸 수 있는 경험을 목표로 해요.

## 🔎 Features

### 원탭 WoL 연결

자주 사용하는 장비를 즐겨찾기로 등록해 두면 드롭다운에서 대상을 고르고 하단 대형 연결 버튼 한 번으로 매직 패킷을 바로 보낼 수 있어요.

처음 연결하는 장비는 **직접 입력** 모드에서 MAC 주소(두 자리 단위 하이픈 자동 서식), IPv4 또는 도메인(DDNS), 포트(기본값 `9`), 별칭을 입력해 즉시 전송하거나 전송과 동시에 즐겨찾기에 추가할 수 있어요.

### 즐겨찾기 및 최근 기록 관리

- **즐겨찾기**: 자주 깨우는 장비를 최대 30개까지 등록하고 최근 사용 순 · 등록 순서 · 별칭 순서로 정렬해 관리할 수 있어요. 각 카드의 전원 버튼으로 바로 전송하거나 패킷 전송 없이 단독으로 등록·수정·삭제할 수 있어요.
  - **예약 전송 · 결과 알림**: 즐겨찾기마다 실행 시각과 반복 요일을 지정해 매직 패킷을 자동으로 보낼 수 있고, 실행 성공·실패 결과를 기기 알림으로 받아볼 수 있어요. 알림을 탭하면 최근 기록 화면으로 바로 이동해요.
  - **JSON 파일 백업**: 기기 변경이나 재설치 시 즐겨찾기와 예약 설정을 로컬 JSON 파일로 내보내고 병합 불러오기할 수 있어요. 불러온 예약은 직접 켜기 전까지 비활성 상태로 복원돼요.
- **최근 기록**: 송신에 성공한 연결 이력은 최대 100개까지 자동 저장돼요. 동일 대상은 중복 생성하지 않고 최신 시각으로 병합하며, 원탭 재전송 · 즐겨찾기 승격 · 삭제 직후 실행 취소를 지원해요.

### 로컬 전용 저장과 편의 기능

- **로컬 WoL 저장 · 광고 끄기 지원**: 즐겨찾기, 최근 기록 등 모든 WoL 데이터는 로그인이나 개발자 서버 전송 없이 기기 내부에 저장해요. 운영을 위한 소형 배너 광고는 설정에서 언제든 무료로 끌 수 있어요.
- **화면 테마 및 다국어**: 시스템 설정 따름 · 라이트 · 다크 테마와 한국어 · 영어(기본 폴백) 앱별 언어 전환을 지원해요.
- **문제 해결 가이드 및 오류 복구**: PC BIOS/UEFI · 랜카드 · 공유기 및 예약 전송 점검 가이드를 앱 안에서 바로 확인할 수 있고, 로컬 저장소 오류가 발생해도 초기화 또는 임시 모드로 안전하게 WoL 전송을 계속 이용할 수 있어요.

## 📱 Screenshots

| <img src="./docs/images/screen-connect.png" width="200" alt="연결 화면 즐겨찾기 모드"> | <img src="./docs/images/screen-connect-direct.png" width="200" alt="연결 화면 직접 입력 모드"> | <img src="./docs/images/screen-history.png" width="200" alt="기록 화면 즐겨찾기 목록"> | <img src="./docs/images/screen-settings.png" width="200" alt="설정 화면"> |
| :------------------------------------------------------------------------------------: | :--------------------------------------------------------------------------------------------: | :------------------------------------------------------------------------------------: | :-----------------------------------------------------------------------: |
|                                  **연결 (즐겨찾기)**                                   |                                      **연결 (직접 입력)**                                      |                                  **기록 (즐겨찾기)**                                   |                                 **설정**                                  |

## 🛠️ Stack

| Area          | Stack                                                    |
| ------------- | -------------------------------------------------------- |
| Language      | Kotlin                                                   |
| Platform      | Android (`minSdk 30`, `targetSdk 37`)                    |
| UI            | Jetpack Compose, Material 3, AndroidX SplashScreen       |
| Architecture  | Clean Architecture, MVI (UDF), Multi-module Architecture |
| Navigation    | Jetpack Navigation 3                                     |
| DI            | Hilt, KSP                                                |
| Storage       | Jetpack DataStore, kotlinx.serialization                 |
| Ads           | Google AdMob, Google UMP                                 |
| Async         | Kotlin Coroutines, Flow                                  |
| Test          | JUnit4, Compose UI Test, Espresso, Coroutines Test       |
| Lint / Format | Android Lint, Detekt, Spotless, ktlint                   |
| CI            | GitHub Actions                                           |

## 📄 More About

- [에이전트 규칙 및 문서 진입점](./AGENTS.md)
- [기능 정책서](./docs/wiki.md)
- [아키텍처 가이드](./docs/ARCHITECTURE.md)
