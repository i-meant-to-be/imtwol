# 디자인·색상 컨벤션
이 문서는 `imtwol` Android 앱의 프로젝트 자체 라이트·다크 컬러 팔레트(`ImtwolColors`), 색상 사용 원칙과 특수 조건, 타이포그래피 스케일, 아이콘 규칙 및 테마 구현 규칙을 정의함.

## 브랜드 기준 원색 팔레트
`i-meant-to-be` 브랜드의 기본 축(`Cream`, `OnCream`, `Indigo`)을 중심으로, 특수 조건에서만 사용하는 상태 보조축(`Teal`, `Amber`, `Rose`)을 기준 원색으로 삼음.

| 원색 토큰 | Hex | Compose 리터럴 | 역할 |
| --- | --- | --- | --- |
| `Cream` | `#FAFAF3` | `0xFFFAFAF3` | 라이트 기본 배경(`background`), 라이트 유채색 위 텍스트(`onBrand`, `onError` 등) |
| `OnCream` | `#3D3D3B` | `0xFF3D3D3B` | 라이트 기본 텍스트·아이콘(`onBackground`), 스낵바 반전 기준색 |
| `Indigo` | `#0000A1` | `0xFF0000A1` | 유일한 상시 브랜드 강조색(`brand` — 연결·저장 CTA, FAB, 전원 아이콘, 입력 포커스) |
| `IndigoDeep` | `#000054` | `0xFF000054` | 다크 브랜드 강조색 위 대비 텍스트·아이콘(`onBrand`) |
| `Teal` | `#1A6E5C` | `0xFF1A6E5C` | 특수 조건 전용: 성공·정상 상태(`success`) |
| `Amber` | `#9E4C08` | `0xFF9E4C08` | 특수 조건 전용: 주의·경고 상태(`warning`) |
| `Rose` | `#B3253F` | `0xFFB3253F` | 특수 조건 전용: 오류·파괴적 액션(`error`) |

- `Teal`·`Amber`·`Rose`는 라이트 배경(`#FAFAF3`)과 모든 라이트 무채색 표면(`#F2F2E8`, `#E4E4D7`) 위에서 WCAG 2.1 AA(4.5:1 이상) 가독성을 확보하도록 명도를 조정함.
- OS 스플래시 단색 Cat 아이콘은 배경 대비를 극대화하기 위해 별도 XML 리소스 `@color/imtwol_splash_icon`(라이트 `#1A1A1A`, 다크 `#FAFAF3`)을 사용함.

## 프로젝트 자체 색상 체계 (`ImtwolColors`)
Material 3의 범용 슬롯(`secondary`, `tertiary`, 5단계 `surfaceContainer` 등)을 그대로 노출하지 않고, `imtwol` 화면 구조에 맞춘 프로젝트 자체 토큰(`ImtwolTheme.colors`)을 단일 기준으로 사용함.

### 기본·무채색·브랜드 역할
화면의 대부분을 차지하는 무채색 계층과 유일한 상시 강조색(`brand`)의 라이트·다크 대응표임.

| `ImtwolColors` 토큰 | Light | Dark | 주요 사용처 |
| --- | --- | --- | --- |
| `background` | `#FAFAF3` | `#141412` | 화면 기본 배경, `TopAppBar` 배경, 비활성 세그먼트 배경 |
| `onBackground` | `#3D3D3B` | `#ECECE4` | 제목·본문 텍스트, 기본 아이콘, 활성 탐색 탭·세그먼트 컨텐츠 |
| `surface` | `#F2F2E8` | `#1E1E1B` | 즐겨찾기·최근 기록 카드, 설정 섹션 카드, 하단 플로팅 바 기본 표면 |
| `surfaceElevated` | `#E4E4D7` | `#2E2E29` | 하단 플로팅 바 활성 탭, 세그먼트 선택 배경, 드롭다운 메뉴, 다이얼로그 |
| `onBackgroundMuted` | `#5C5C57` | `#B5B5AC` | 보조 설명(`MAC · 대상 주소:포트`), placeholder, 비활성 탭 아이콘·이름, 중립 보조 액션(`☆`, `⋮`, 휴지통) |
| `border` | `#787872` | `#8E8E85` | 입력 필드 테두리, 체크박스·라디오 외곽선 (WCAG UI 3.0:1 이상) |
| `divider` | `#D4D4C8` | `#3D3D37` | 카드·플로팅 바·세그먼트 외곽선, `HorizontalDivider` |
| `brand` | `#0000A1` | `#B8BEFF` | 대형 연결 버튼, 저장 버튼, 즐겨찾기 추가 FAB, 카드 전원 아이콘, 입력 포커스, 체크·라디오 활성, 선택된 정렬 옵션 |
| `onBrand` | `#FAFAF3` | `#000054` | `brand` 위 아이콘·텍스트 |

- 다크 모드는 순수 검정(`#000000`)이나 차가운 회색 대신 `Cream` 축의 따뜻한 어두운 톤(`#141412`~`#2E2E29`)을 사용해 라이트·다크 전환 시 브랜드 톤 일관성을 유지함.
- 다크 모드 유채색은 어두운 배경 위에서 눈부심을 줄이고 WCAG 2.1 AA 이상 대비를 유지하도록 채도를 낮추고 명도를 높인 톤으로 보정함.

### 특수 조건 상태 및 반전 역할
특수한 상태 전달이나 반전 피드백에 한해 사용하는 역할의 라이트·다크 대응표임.

| `ImtwolColors` 토큰 | Light | Dark | 주요 사용처 |
| --- | --- | --- | --- |
| `success` / `onSuccess` | `#1A6E5C` / `#FAFAF3` | `#7AD4BF` / `#07352B` | [예약] 송신 성공 피드백 아이콘, 로컬 네트워크 정상 연결 표시 |
| `successSurface` / `onSuccessSurface` | `#D5ECE6` / `#0B382E` | `#165245` / `#D5ECE6` | [예약] 성공 상태 배지·안내 컨테이너 |
| `warning` / `onWarning` | `#9E4C08` / `#FAFAF3` | `#F5B073` / `#472103` | 주의·경고 강조 아이콘·텍스트 |
| `warningSurface` / `onWarningSurface` | `#FBE6D2` / `#472103` | `#6E3608` / `#FBE6D2` | 임시 모드 안내 배너(`TemporaryModeBanner`), 로컬 네트워크 미연결 경고 배너 |
| `error` / `onError` | `#B3253F` / `#FAFAF3` | `#FF9EAD` / `#590B1C` | 입력 유효성 오류, 송신 실패, 삭제·초기화 등 파괴적 액션 |
| `errorSurface` / `onErrorSurface` | `#FBE0E5` / `#520C1B` | `#7D192D` / `#FBE0E5` | 오류 안내 카드·배너 배경 |
| `inverseSurface` / `onInverseSurface` | `#3D3D3B` / `#FAFAF3` | `#ECECE4` / `#3D3D3B` | 스낵바 배경 및 메시지 텍스트 |
| `inverseBrand` | `#B8BEFF` | `#0000A1` | 스낵바 액션 버튼(`실행 취소` 등) |
| `scrim` | `#000000` | `#000000` | 모달 다이얼로그 뒤 딤드 오버레이 |

## 색상 사용 원칙 및 특수 조건
시각적 산만함을 막기 위해 화면의 대부분을 무채색으로 억제하고, 브랜드 강조색 1개를 기본 축으로 삼으며, 서브 유채색 3종(`success`·`warning`·`error`)은 아래 조건을 만족할 때만 제한적으로 사용함.

### 기본 위계 원칙 (무채색 크롬 + 브랜드 단일 강조)
탐색·구조 영역에는 유채색을 배제하고 핵심 실행 액션에만 브랜드 색을 집중함.
- **탐색 크롬 (`surface` / `surfaceElevated` / `onBackground` / `onBackgroundMuted`)**: [메인 화면](../screens/main.md) 하단 플로팅 네비게이션 바 활성 탭과 `기록` 탭 세그먼트 버튼 선택 상태는 무채색 대비(`surfaceElevated` + `onBackground`)로 구분함.
- **핵심 CTA 및 실행 강조 (`brand` / `onBrand`)**: `연결` 탭의 대형 원형 연결 버튼, [즐겨찾기 추가 화면](../screens/favorite-add.md) 저장 버튼, `기록` 탭 즐겨찾기 추가 FAB, 카드 원탭 전원 아이콘, 포커스된 입력 필드 테두리, 체크박스·라디오 활성 상태, 선택된 정렬 옵션에 사용함.
- **중립 보조 액션 (`onBackgroundMuted`)**: 최근 기록 카드의 즐겨찾기 승격 빈 별(`☆`), 더보기(`⋮`), 개별 삭제 아이콘 등 중립 아이콘에는 유채색을 쓰지 않음.
- **스낵바 (`inverseSurface` / `onInverseSurface` / `inverseBrand`)**: 전송 결과 알림과 삭제 직후 `실행 취소` 액션에 사용함.
- **OS 스플래시 단색 아이콘 표기**: [스플래시 화면](../screens/splash.md)은 AndroidX SplashScreen API의 단일 시스템 스플래시로 표시하며, 라이트(`#FAFAF3`)·다크(`#141412`) 배경 위에 원형 배경 없는 단색 Cat 아이콘(`#1A1A1A` / `#FAFAF3`)을 적용함.

### 특수 조건 전용 3색 (`Teal` · `Amber` · `Rose`) 허용 기준
서브 유채색 3종은 임의 장식이나 상시 탐색 UI에 쓰지 않고 아래 네 조건을 모두 지킬 때만 사용함.
- **의미 기반 상태 전달**: `success`(`Teal`)는 성공·정상 연결, `warning`(`Amber`)은 주의·임시 모드 경고, `error`(`Rose`)는 입력 오류·실패·파괴적 액션처럼 고정된 의미 전달에만 사용함.
- **소면적 카테고리 식별 (선택적 확장)**: 성격이 상호 배타적인 항목을 구분해야 하는 경우에 한해 작은 아이콘(20~24dp)·상태 점·짧은 배지 같은 소면적 요소에만 예외적으로 허용하며, 하단 3탭처럼 탐색을 위한 요소에는 적용하지 않음.
- **면적 제한 (90 / 9 / 1 기준)**: 화면의 약 90%는 무채색, 약 9%는 `brand`, 서브 3색은 1% 이하의 소면적 요소 또는 예외 상황 배너로 제한함. 하단 탭 바·세그먼트 버튼·대형 버튼 같은 상시 노출 컨테이너에는 절대 사용하지 않음.
- **대기 화면 동시 노출 억제**: 정상 대기(Idle) 상태에서는 `brand` 외 유채색이 노출되지 않도록 유지하며, 오류·임시 모드·삭제 메뉴 등 특수 이벤트가 발생했을 때만 해당하는 1색을 표시함.

## 타이포그래피
Android 기본 시스템 산세리프(`FontFamily.Default`)를 사용해 별도 번들 폰트 없이 한글·영문 가독성과 경량 APK를 유지하며, 주요 역할별 타이포그래피 스케일을 고정함.

| Material 3 역할 | Weight | Size | Line Height | Letter Spacing | 주요 사용처 |
| --- | --- | --- | --- | --- | --- |
| `headlineLarge` | `Bold` (700) | `32sp` | `40sp` | `-0.5sp` | 대형 강조 제목 |
| `titleLarge` | `SemiBold` (600) | `22sp` | `28sp` | `0sp` | 상단 앱바(`TopAppBar`) 타이틀 (`연결`, `기록`, `설정`) |
| `titleMedium` | `SemiBold` (600) | `16sp` | `24sp` | `0.15sp` | 즐겨찾기·최근 기록 카드 주 텍스트, 다이얼로그·섹션 제목 |
| `bodyLarge` | `Normal` (400) | `16sp` | `24sp` | `0.25sp` | 입력 필드 텍스트, 기본 본문 |
| `bodyMedium` | `Normal` (400) | `14sp` | `20sp` | `0.25sp` | 보조 설명(`MAC · 대상 주소:포트`), 도움말 가이드, 스낵바 메시지 |
| `labelLarge` | `SemiBold` (600) | `14sp` | `20sp` | `0.1sp` | 핵심 CTA 버튼(`연결`, `저장`), 세그먼트 버튼, 다이얼로그 액션 |
| `labelMedium` | `Medium` (500) | `12sp` | `16sp` | `0.4sp` | 배지·보조 태그·하단 탭 이름 |

- 화면·컴포넌트에서 `fontSize`나 `fontWeight`를 임의로 하드코딩하지 않고 `MaterialTheme.typography.*` 역할을 우선 참조함.
- 표에 없는 타이포그래피 역할은 기본값을 유지하며, 필요 시 `feature/src/main/java/com/imeanttobe/wol/feature/theme/Type.kt`에 단일 원본으로 추가함.

## 아이콘
경량 APK 유지와 시각적 일관성을 위해 외부 아이콘 라이브러리(`material-icons-extended`)를 도입하지 않고 Google 공식 Material Symbols의 `Rounded` 스타일 Vector Drawable을 직접 관리함.
- **출처 및 라이선스**: Google Fonts [Material Symbols & Icons](https://fonts.google.com/icons) 및 공식 `google/material-design-icons` 저장소(Apache License 2.0) 에셋을 사용함.
- **스타일 기준**: **`Rounded`** (`Material Symbols Rounded`, `24dp`, `Weight 400`, `Grade 0`, `Optical size 24`)을 기본 스타일로 통일함. 기본 상태는 비채움(`Fill 0`)을 사용하고, 채움이 필요한 아이콘(`ic_star` 등)에 한해 채움(`Fill 1`)을 적용함.
- **저장 위치 및 작성 규칙**: 모든 앱 UI 아이콘은 `feature/src/main/res/drawable/ic_*.xml`에 단일 관리하며, 단색 패스(`#FF000000`)와 Compose `Icon(..., tint = ...)` 조합으로 테마 색상을 적용함. 방향성이 있는 아이콘(`ic_arrow_back`, `ic_chevron_right` 등)에는 `android:autoMirrored="true"`를 선언함.
- **취득 방법**:
  - **Google Fonts Icons 웹**: [Material Symbols & Icons](https://fonts.google.com/icons)에서 아이콘을 검색하고 스타일을 `Rounded`(`Fill 0` 또는 `1`, `Weight 400`, `Optical size 24dp`)로 설정한 뒤 `Android` 탭에서 Vector Drawable XML을 내려받아 `feature/src/main/res/drawable/ic_<name>.xml`에 배치함.
  - **공식 GitHub 저장소**: `google/material-design-icons` 저장소의 `symbols/android/<icon_name>/materialsymbolsrounded/`(Android XML) 또는 `symbols/web/<icon_name>/materialsymbolsrounded/`(SVG)에서 공식 에셋을 가져와 변환·배치함.
  - **Android Studio**: `:feature` 모듈의 `res/drawable`에서 `New > Vector Asset`을 실행해 공식 SVG를 Vector Drawable XML로 가져올 수 있음.

### 런처·스플래시 및 스토어 아이콘
런처, OS 스플래시, 연결 탭 대형 연결 버튼, Google Play 등록정보는 같은 Cat 디자인을 사용함. [Figma 원본](https://www.figma.com/design/LFMLPMEDreySIKpd3W4zp4/Cat?node-id=1001-2&m=dev)
- 일반·원형 런처 아이콘은 `:app`의 `mipmap-anydpi`에서 같은 108dp 전경·배경을 참조하며, 전경을 Android 13 이상 테마 아이콘의 단색 레이어로도 사용함.
- OS 스플래시 아이콘(`app/src/main/res/drawable/ic_splash_icon.xml`)은 원형 배경 없이 108dp 벡터 캔버스의 중앙 2/3 안전 영역(OS 스플래시 288dp 영역 내 192dp 원형 마스크 비율과 동일)에 Cat 전경을 배치하고 `@color/imtwol_splash_icon`(라이트 `#1A1A1A`, 다크 `#FAFAF3`) tint를 적용함.
- 연결 탭 대형 연결 버튼 아이콘(`feature/src/main/res/drawable/ic_imtwol_cat.xml`)은 같은 Cat·전원 심볼을 여백 없이 중앙 정렬해 배치하고 Compose `Icon`의 `onBrand` tint를 적용함.
- 런처에서 전원 심볼과 고양이 눈·귀는 원형 마스크 안에 배치하고, 얼굴 윤곽과 수염은 마스크 가장자리까지 이어지게 함.
- [Google Play 등록용 PNG](../../store/google-play/app-icon.png)는 원본 정사각형 구도로 512 × 512px로 출력함.

## Android 테마 구현 및 작성 규칙
프로젝트 자체 색상 토큰의 단일 원본을 유지하고 Material 3 기본 위젯과 시스템 UI가 어긋나지 않도록 아래 규칙을 준수함.
- **단일 원본 위치 (`:feature`)**: 모든 Compose 색상 원색 토큰, `ImtwolColors`(`LightImtwolColors`·`DarkImtwolColors`) 및 타이포그래피 스케일 정의는 `feature/src/main/java/com/imeanttobe/wol/feature/theme/Color.kt`, `Type.kt`, `Theme.kt`에서만 관리함.
- **자체 토큰 전용 참조 및 하드코딩 금지**: Composable 화면·컴포넌트 코드에서는 `ImtwolTheme.colors.*`만 참조하며, `Color(0xFF...)` 리터럴이나 `MaterialTheme.colorScheme.*`를 직접 참조하지 않음.
- **내부 Material 3 브리지**: `OutlinedTextField`, `Checkbox`, `RadioButton`, `AlertDialog`, `Snackbar` 등 Material 3 컴포넌트의 기본 스타일 동기화를 위해 `Theme.kt` 내부에서만 `ImtwolColors.toMaterialColorScheme()` 브리지를 제공함. 브리지에서 `secondary`·`tertiary` 슬롯은 무채색(`onBackground`, `surfaceElevated`)으로 매핑해 `Teal`·`Amber`가 일반 컴포넌트에 유출되지 않도록 차단함.
- **Dynamic Color 미사용**: 브랜드 정체성과 자체 팔레트 일관성을 유지하기 위해 `ImtwolTheme`은 OS Dynamic Color를 적용하지 않고 `ThemeMode`(`SYSTEM`, `LIGHT`, `DARK`) 설정에 따라 `LightImtwolColors`와 `DarkImtwolColors`만 전환함.
- **시스템 UI 및 리소스 정리 (`:app`)**: `app/src/main/res/values/themes.xml`, `app/src/main/res/values-night/themes.xml`, `app/src/main/res/values/colors.xml`, `app/src/main/res/values-night/colors.xml`에서 `Theme.Imtwol`과 `Theme.Imtwol.Starting`(`Theme.SplashScreen`)을 관리해 OS 스플래시와 초기 윈도우 배경이 라이트(`#FAFAF3`)·다크(`#141412`) 배경으로 자연스럽게 이어지도록 유지함.
- **토큰 명명 규칙**: `Color.kt`의 원색 상수는 파스칼 케이스(`Cream`, `OnCream`, `Indigo`, `IndigoDeep`, `Teal`, `Amber`, `Rose`)를 사용하고, 라이트·다크 파생 톤은 역할과 모드가 드러나는 이름(예: `SurfaceLight`, `SurfaceElevatedDark`, `WarningSurfaceLight`)으로 일관되게 명명함.
- **접근성 기준**: 새 색상을 추가하거나 조정할 때는 본문 텍스트·아이콘 `4.5:1` 이상, UI 테두리 `3.0:1` 이상의 WCAG 2.1 AA 명도 대비를 단위 테스트(`ImtwolColorSchemeTest`)로 검증함.
