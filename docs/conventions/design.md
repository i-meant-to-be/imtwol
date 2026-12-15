# 디자인·색상 컨벤션
이 문서는 `imtwol` Android 앱의 브랜드 컬러 팔레트, Material 3 라이트·다크 `ColorScheme` 매핑, 타이포그래피 스케일, 아이콘 규칙, 시맨틱 사용 기준 및 테마 작성 규칙을 정의함.

## 브랜드 원색 팔레트
`i-meant-to-be` 브랜드의 핵심 색(`Indigo`, `Cream`)과 스플릿 컴플리멘터리·삼각 배색 보조축(`Teal`, `Amber`, `Rose`)을 기준 원색으로 삼음.

| 원색 토큰 | Hex | Compose 리터럴 | 원본 역할 및 Android 매핑 |
| --- | --- | --- | --- |
| `Cream` | `#FAFAF3` | `0xFFFAFAF3` | 라이트 기본 배경 (`background`, `surface`), 라이트 유채색 위 텍스트 (`onPrimary` 등) |
| `OnCream` | `#3D3D3B` | `0xFF3D3D3B` | 라이트 기본 텍스트·아이콘 (`onBackground`, `onSurface`) |
| `OnCreamEnhanced` | `#1A1A1A` | `0xFF1A1A1A` | 라이트 고강조 제목·OS 스플래시 단색 아이콘 기준색 |
| `Indigo` | `#0000A1` | `0xFF0000A1` | 핵심 브랜드 강조색 (`primary` — 연결·저장 CTA, 선택 상태) |
| `IndigoEnhanced` | `#000054` | `0xFF000054` | `Indigo` 고강조 대비색 (라이트 `onPrimaryContainer`, 다크 `onPrimary`) |
| `Teal` | `#1F7A66` | `0xFF1F7A66` | 보조 강조색 (`secondary` — 탐색 활성·보조 액션·성공 계열) |
| `Amber` | `#B35A0F` | `0xFFB35A0F` | 3차 강조색 (`tertiary` — 주의·경고 안내, 즐겨찾기 강조) |
| `Rose` | `#B3253F` | `0xFFB3253F` | 오류·파괴적 강조색 (`error` — 입력 오류, 송신 실패, 삭제 확인) |

- `Rose`·`Amber`·`Teal`은 `Indigo`(HSL 240°)와 남색 계열을 피한 보조축이며, 라이트 배경(`Cream`) 위에서 WCAG 2.1 AA(4.5:1 이상) 가독성을 확보하도록 낮은 명도를 유지함.
- 웹의 hover용 `-enhanced` 색상은 터치 중심 Android 환경에서 고강조 대비 역할(`IndigoEnhanced`, `OnCreamEnhanced`)로 전환하고, 눌림·포커스 피드백은 Material 3 기본 상태 레이어(Ripple)로 처리함.

## Material 3 ColorScheme 매핑
`ThemeMode`(`SYSTEM`, `LIGHT`, `DARK`) 전환 시 라이트와 다크 모든 환경에서 명도 대비와 브랜드 일관성을 유지하도록 `ColorScheme` 전체 역할을 정의함.

### 브랜드 및 시맨틱 역할
핵심 액션, 선택 상태, 보조 강조, 오류 피드백에 사용하는 유채색 역할의 라이트·다크 대응표임.

| Material 3 역할 | Light | Dark | 주요 사용처 |
| --- | --- | --- | --- |
| `primary` | `#0000A1` | `#B8BEFF` | 대형 연결 버튼, 저장 버튼, 활성 체크박스, 포커스 테두리 |
| `onPrimary` | `#FAFAF3` | `#000054` | `primary` 위 아이콘·텍스트 |
| `primaryContainer` | `#E4E5F8` | `#1A2078` | FAB, 강조 칩·선택 컨테이너 배경 |
| `onPrimaryContainer` | `#000054` | `#E4E5F8` | `primaryContainer` 위 아이콘·텍스트 |
| `secondary` | `#1F7A66` | `#7AD4BF` | 보조 강조 액션, 성공 계열 강조 아이콘 |
| `onSecondary` | `#FAFAF3` | `#07352B` | `secondary` 위 아이콘·텍스트 |
| `secondaryContainer` | `#D5ECE6` | `#165245` | 하단 플로팅 네비게이션 바 활성 탭 컨테이너, 세그먼트 버튼 선택 배경 |
| `onSecondaryContainer` | `#0B382E` | `#D5ECE6` | `secondaryContainer` 위 아이콘·텍스트 |
| `tertiary` | `#B35A0F` | `#F5B073` | 주의·경고 강조, 즐겨찾기 별 강조 |
| `onTertiary` | `#FAFAF3` | `#472103` | `tertiary` 위 아이콘·텍스트 |
| `tertiaryContainer` | `#FBE6D2` | `#6E3608` | 경고 배너·임시 모드 안내 컨테이너 |
| `onTertiaryContainer` | `#472103` | `#FBE6D2` | `tertiaryContainer` 위 아이콘·텍스트 |
| `error` | `#B3253F` | `#FF9EAD` | 입력 유효성 오류, 송신 실패, 삭제 등 파괴적 액션 |
| `onError` | `#FAFAF3` | `#590B1C` | `error` 위 아이콘·텍스트 |
| `errorContainer` | `#FBE0E5` | `#7D192D` | 오류 안내 카드·배너 배경 |
| `onErrorContainer` | `#520C1B` | `#FBE0E5` | `errorContainer` 위 아이콘·텍스트 |

- 다크 모드 유채색은 어두운 배경(`#141412`) 위에서 눈부심을 줄이고 WCAG 2.1 AA 이상 대비를 유지하도록 채도를 낮추고 명도를 높인 톤(Material 3 Tone 80/20/30/90 기준)으로 보정함.

### 배경·표면·외곽선 및 반전 역할
`Cream`(`#FAFAF3`)의 따뜻한 무채색 축을 라이트 표면 계층과 다크 웜 차콜 표면 계층으로 확장함.

| Material 3 역할 | Light | Dark | 주요 사용처 |
| --- | --- | --- | --- |
| `background` / `surface` | `#FAFAF3` | `#141412` | 화면 기본 배경, `TopAppBar` 기본 배경 |
| `onBackground` / `onSurface` | `#3D3D3B` | `#ECECE4` | 본문 텍스트, 기본 아이콘 |
| `surfaceVariant` | `#E8E8DC` | `#2C2C27` | 보조 표면 구분 배경 |
| `onSurfaceVariant` | `#5C5C57` | `#B5B5AC` | 보조 설명(`MAC · 대상 주소:포트`), placeholder, 비활성 탭 아이콘 |
| `surfaceContainerLowest` | `#FFFFFF` | `#0F0F0D` | 최하위 강조 표면 |
| `surfaceContainerLow` | `#F5F5EC` | `#1B1B18` | 즐겨찾기·최근 기록 카드, 설정 섹션 배경 |
| `surfaceContainer` | `#EFEFE4` | `#22221F` | 하단 플로팅 네비게이션 바, 드롭다운 메뉴 배경 |
| `surfaceContainerHigh` | `#E9E9DD` | `#2B2B27` | 모달 다이얼로그, 강조 카드 배경 |
| `surfaceContainerHighest` | `#E2E2D5` | `#353530` | 최상위 컨테이너, 비활성 배지·스위치 트랙 |
| `outline` | `#787872` | `#8E8E85` | 입력 필드 테두리, 체크박스 외곽선 |
| `outlineVariant` | `#D4D4C8` | `#3D3D37` | 미세한 구분선(`HorizontalDivider`), 카드 외곽선 |
| `inverseSurface` | `#2E2E2B` | `#ECECE4` | 스낵바 배경 |
| `inverseOnSurface` | `#FAFAF3` | `#2E2E2B` | 스낵바 메시지 텍스트 |
| `inversePrimary` | `#B8BEFF` | `#0000A1` | 스낵바 액션 버튼(`실행 취소` 등) |
| `scrim` | `#000000` | `#000000` | 모달 다이얼로그 뒤 딤드 오버레이 |

- 다크 모드는 순수 검정(`#000000`)이나 차가운 회색 대신 `Cream` 축의 따뜻한 어두운 톤(`#141412`~`#353530`)을 사용해 라이트·다크 전환 시 브랜드 톤 일관성을 유지함.
- 고강조 제목이나 OS 스플래시 아이콘처럼 기본 `onSurface`보다 더 높은 대비가 필요할 때는 라이트 `#1A1A1A`(`OnCreamEnhanced`), 다크 `#FAFAF3`(`Cream`) 확장 강조 토큰을 사용함.

## UI 역할별 색상 적용 기준
`imtwol` 화면 구성 요소와 상태별 색상 사용을 통일해 시각적 위계를 일관되게 유지함.
- **핵심 CTA 및 선택 강조 (`primary` / `onPrimary`)**: [메인 화면](../screens/main.md) `연결` 탭의 대형 원형 연결 버튼, [즐겨찾기 추가 화면](../screens/favorite-add.md) 저장 버튼, 포커스된 입력 필드 테두리에 사용함.
- **탐색·전환 및 보조 강조 (`secondary` / `secondaryContainer`)**: 하단 플로팅 네비게이션 바 활성 탭 컨테이너, `기록` 탭 세그먼트 버튼 선택 상태, 보조 강조 아이콘에 사용함.
- **주의·경고 및 즐겨찾기 강조 (`tertiary` / `tertiaryContainer`)**: 로컬 네트워크 미연결 상태의 브로드캐스트 경고 안내, 임시 모드 안내, 즐겨찾기 별 강조 등에 사용함.
- **오류 및 파괴적 액션 (`error` / `errorContainer`)**: MAC·포트 인라인 입력 오류, WoL 송신 실패, 저장소 손상 다이얼로그, 기록 삭제 확인 버튼에 사용함.
- **스낵바 (`inverseSurface` / `inverseOnSurface` / `inversePrimary`)**: 전송 결과 알림과 삭제 직후 `실행 취소` 액션에 사용함.
- **OS 스플래시 단색 아이콘 표기**: [스플래시 화면](../screens/splash.md)은 AndroidX SplashScreen API의 단일 시스템 스플래시로 표시하며, 라이트(`#FAFAF3`)·다크(`#141412`) 배경 위에 원형 배경 없는 단색 Cat 아이콘(`#1A1A1A` / `#FAFAF3`)을 적용해 명도 대비를 확보함.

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
| `labelMedium` | `Medium` (500) | `12sp` | `16sp` | `0.4sp` | 배지·보조 태그 |

- 화면·컴포넌트에서 `fontSize`나 `fontWeight`를 임의로 하드코딩하지 않고 `MaterialTheme.typography.*` 역할을 우선 참조함.
- 표에 없는 Material 3 타이포그래피 역할은 기본값을 유지하며, 필요 시 `feature/src/main/java/com/imeanttobe/wol/feature/theme/Type.kt`에 단일 원본으로 추가함.

## 아이콘
경량 APK 유지와 시각적 일관성을 위해 외부 아이콘 라이브러리(`material-icons-extended`)를 도입하지 않고 Google 공식 Material Symbols의 `Rounded` 스타일 Vector Drawable을 직접 관리함.
- **출처 및 라이선스**: Google Fonts [Material Symbols & Icons](https://fonts.google.com/icons) 및 공식 `google/material-design-icons` 저장소(Apache License 2.0) 에셋을 사용함.
- **스타일 기준**: **`Rounded`** (`Material Symbols Rounded`, `24dp`, `Weight 400`, `Grade 0`, `Optical size 24`)을 기본 스타일로 통일함. 기본 상태는 비채움(`Fill 0`)을 사용하고, 즐겨찾기 활성 강조 등 채움이 필요한 아이콘(`ic_star` 등)에 한해 채움(`Fill 1`)을 적용함.
- **저장 위치 및 작성 규칙**: 모든 앱 UI 아이콘은 `feature/src/main/res/drawable/ic_*.xml`에 단일 관리하며, 단색 패스(`#FF000000`)와 Compose `Icon(..., tint = ...)` 조합으로 테마 색상을 적용함. 방향성이 있는 아이콘(`ic_arrow_back`, `ic_chevron_right` 등)에는 `android:autoMirrored="true"`를 선언함.
- **취득 방법**:
  - **Google Fonts Icons 웹**: [Material Symbols & Icons](https://fonts.google.com/icons)에서 아이콘을 검색하고 스타일을 `Rounded`(`Fill 0` 또는 `1`, `Weight 400`, `Optical size 24dp`)로 설정한 뒤 `Android` 탭에서 Vector Drawable XML을 내려받아 `feature/src/main/res/drawable/ic_<name>.xml`에 배치함.
  - **공식 GitHub 저장소**: `google/material-design-icons` 저장소의 `symbols/android/<icon_name>/materialsymbolsrounded/`(Android XML) 또는 `symbols/web/<icon_name>/materialsymbolsrounded/`(SVG)에서 공식 에셋을 가져와 변환·배치함.
  - **Android Studio**: `:feature` 모듈의 `res/drawable`에서 `New > Vector Asset`을 실행해 공식 SVG를 Vector Drawable XML로 가져올 수 있음.

### 런처·스플래시 및 스토어 아이콘
런처, OS 스플래시, Google Play 등록정보는 같은 Cat 디자인을 사용함. [Figma 원본](https://www.figma.com/design/LFMLPMEDreySIKpd3W4zp4/Cat?node-id=1001-2&m=dev)
- 일반·원형 런처 아이콘은 `:app`의 `mipmap-anydpi`에서 같은 108dp 전경·배경을 참조하며, 전경을 Android 13 이상 테마 아이콘의 단색 레이어로도 사용함.
- OS 스플래시 아이콘(`app/src/main/res/drawable/ic_splash_icon.xml`)은 원형 배경 없이 108dp 벡터 캔버스의 중앙 2/3 안전 영역(OS 스플래시 288dp 영역 내 192dp 원형 마스크 비율과 동일)에 Cat 전경을 배치하고 `@color/imtwol_splash_icon`(라이트 `#1A1A1A`, 다크 `#FAFAF3`) tint를 적용함.
- 런처에서 전원 심볼과 고양이 눈·귀는 원형 마스크 안에 배치하고, 얼굴 윤곽과 수염은 마스크 가장자리까지 이어지게 함.
- [Google Play 등록용 PNG](../../store/google-play/app-icon.png)는 원본 정사각형 구도로 512 × 512px로 출력함.

## Android 테마 구현 및 작성 규칙
색상·타이포그래피 토큰의 단일 원본을 유지하고 Android 시스템 UI와 Material 3 테마 동작이 어긋나지 않도록 아래 규칙을 준수함.
- **단일 원본 위치 (`:feature`)**: 모든 Compose 색상 원색 토큰, `LightColorScheme`·`DarkColorScheme` 및 타이포그래피 스케일 정의는 `feature/src/main/java/com/imeanttobe/wol/feature/theme/Color.kt`, `Type.kt`, `Theme.kt`에서만 관리함.
- **하드코딩 금지**: Composable 화면·컴포넌트 코드에 `Color(0xFF...)` 리터럴을 직접 작성하지 않고 `MaterialTheme.colorScheme.*` 또는 테마 확장 토큰만 참조함.
- **Dynamic Color 정책**: `Cream`·`Indigo` 브랜드 정체성을 유지하기 위해 `ImtwolTheme`의 `dynamicColor` 기본값은 `false`로 고정하며, `ThemeMode`(`SYSTEM`, `LIGHT`, `DARK`) 설정에 따라 `LightColorScheme`과 `DarkColorScheme`을 전환함.
- **시스템 UI 및 리소스 정리 (`:app`)**: `app/src/main/res/values/themes.xml`, `app/src/main/res/values-night/themes.xml`, `app/src/main/res/values/colors.xml`, `app/src/main/res/values-night/colors.xml`에서 `Theme.Imtwol`과 `Theme.Imtwol.Starting`(`Theme.SplashScreen`)을 관리해 OS 스플래시와 초기 윈도우 배경이 라이트(`#FAFAF3`)·다크(`#141412`) 배경으로 자연스럽게 이어지도록 유지함.
- **토큰 명명 규칙**: `Color.kt`의 원색 상수는 파스칼 케이스(`Cream`, `OnCream`, `OnCreamEnhanced`, `Indigo`, `IndigoEnhanced`, `Teal`, `Amber`, `Rose`)를 사용하고, 라이트·다크 파생 톤은 역할과 모드가 드러나는 이름(예: `IndigoDark`, `IndigoContainerLight`, `SurfaceDark`)으로 일관되게 명명함.
- **접근성 기준**: 새 색상을 추가하거나 조정할 때는 본문 텍스트·아이콘 `4.5:1` 이상, 대형 텍스트·UI 테두리 `3.0:1` 이상의 WCAG 2.1 AA 명도 대비를 검증함.
