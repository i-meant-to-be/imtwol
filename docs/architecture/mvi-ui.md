# MVI + UDF 및 Feature UI 계약
이 문서는 [아키텍처 가이드](../ARCHITECTURE.md)가 편입한 상세 계약으로, `:feature` 모듈의 전통적 단일 `UiState` 기반 MVI + UDF 구조와 Compose UI 작성 규칙을 정의함.

## 단방향 데이터 흐름(UDF)과 구성 요소
별도 외부 MVI 프레임워크 없이 Kotlin `StateFlow`와 `Channel`만으로 예측 가능한 단방향 흐름(`UI → Intent → ViewModel → UiState / Effect → UI`)을 구성함.
- **`UiState`**: 화면에 지속적으로 표시할 모든 데이터를 담는 **단일 불변 `data class`**임.
- **`Intent`**: 사용자 조작이나 화면 생명주기 이벤트를 표현하는 `sealed interface`이며 `ViewModel`의 유일한 외부 입력임.
- **`Effect`**: 화면 이동 요청, 스낵바·토스트 표시처럼 재구성(Recomposition) 시 반복 실행되면 안 되는 일회성 이벤트를 표현하는 `sealed interface`임.
- **`ViewModel`**: 단일 `StateFlow<UiState>`와 일회성 `Flow<Effect>`를 소유하고 `onIntent(intent)`에서 `:domain`의 UseCase를 호출해 상태를 통째로 갱신함.
- **`Screen`**: `ViewModel`과 연결되어 `UiState` 구독, `Intent` 전달, `Effect` 수집 및 상위 콜백 호출을 담당함.
- **`Content`**: `ViewModel` 참조 없이 순수 `(uiState: UiState, onIntent: (Intent) -> Unit)`만으로 UI를 렌더링함.

## Contract 작성 규칙
화면별로 `{Name}Contract.kt` 파일 하나에 `UiState`, `Intent`, `Effect`를 모아 화면의 입출력 계약을 명확히 드러냄.
```kotlin
data class ConnectUiState(
    val mode: InputMode = InputMode.DirectInput,
    val favorites: List<FavoriteUiModel> = emptyList(),
    val selectedFavoriteId: String? = null,
    val macInput: String = "",
    val hostInput: String = "",
    val portInput: String = "",
    val aliasInput: String = "",
    val shouldSaveToFavorite: Boolean = false,
    val isSending: Boolean = false,
    val macError: UiText? = null,
)

sealed interface ConnectIntent {
    data class SelectFavorite(val id: String) : ConnectIntent
    data object SelectDirectInput : ConnectIntent
    data class ChangeMac(val value: String) : ConnectIntent
    data object ClickConnect : ConnectIntent
}

sealed interface ConnectEffect {
    data class ShowSnackbar(val message: UiText) : ConnectEffect
}
```
- **단일 `data class UiState` 통째 갱신**: 화면 상태를 여러 개의 `StateFlow`나 개별 `mutableStateOf`로 쪼개지 않고 하나의 `data class UiState`에 응집함. 불리언 프로퍼티는 `is`, `has`, `can`, `should` 접두어를 사용함.
- **`Intent` 명명과 범위**: `ClickConnect`, `ChangeMac`, `DeleteHistory`처럼 동사+목적어 형태로 작성하고 처리에 필요한 최소 값만 담음. UseCase 응답 같은 내부 비동기 결과를 `Intent`로 재포장하지 않음.
- **`UiState`와 `Effect` 구분**: 화면 회전이나 재구성 후에도 유지되어야 하는 값(입력값, 인라인 에러, 로딩 여부, 다이얼로그 노출 상태)은 `UiState`에 두고, 스낵바 알림·화면 복귀/전환처럼 한 번 소비되고 사라져야 하는 사건만 `Effect`로 분리함.

## ViewModel 상태 갱신 및 비동기 규칙
`ViewModel`은 `onIntent` 단일 진입점으로 이벤트를 처리하고 `MutableStateFlow.update { it.copy(...) }`로 불변 `UiState`를 원자적으로 교체함.
```kotlin
class ConnectViewModel(
    private val sendWakeOnLanUseCase: SendWakeOnLanUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(ConnectUiState())
    val uiState: StateFlow<ConnectUiState> = _uiState.asStateFlow()

    private val _effect = Channel<ConnectEffect>(Channel.BUFFERED)
    val effect: Flow<ConnectEffect> = _effect.receiveAsFlow()

    fun onIntent(intent: ConnectIntent) {
        when (intent) {
            is ConnectIntent.ChangeMac -> _uiState.update {
                it.copy(macInput = intent.value, macError = null)
            }
            ConnectIntent.ClickConnect -> sendPacket()
            ...
        }
    }
}
```
- `when (intent)` 분기는 새 `Intent` 추가 시 컴파일러가 누락을 잡도록 `else` 없이 작성함.
- 상태 변경은 항상 `_uiState.update { current -> current.copy(...) }`(또는 순수 상태 계산 함수)로 새 `UiState` 인스턴스를 생성해 통째로 갱신하며, 내부에 별도 가변 UI 상태 원본을 두지 않음.
- 연타 방지가 필요한 송신·저장 작업은 코루틴 `suspend` 진입 전에 `isSending` 등 가드를 먼저 확인·갱신함.
- 비동기 작업은 `viewModelScope`에서 실행하며 `CancellationException`은 삼키지 않고 다시 던짐.
- `ViewModel`은 `:domain`의 UseCase만 호출하며 `:data` 구현체, Android `Context`, 네비게이션 컨트롤러를 직접 참조하지 않음.
- **다국어 텍스트 전달**: `ViewModel`, `UiState`, `Effect`에는 번역이 고정된 리터럴 `String` 대신 `UiText`(`@StringRes` + 인자) 또는 도메인 오류 타입을 담고, Composable 경계에서 `stringResource`로 해석해 언어 전환 시 즉시 반영하고 순수 JVM 테스트 가능성을 유지함. 카피 작성·문자열 리소스·접근성·로케일 규칙은 [UX 라이팅·국제화 컨벤션](../conventions/ux-writing-i18n.md)을 따름.

## Screen·Content 분리 및 네비게이션 경계
UI 테스트와 Compose `@Preview`가 `ViewModel`이나 프레임워크 의존성 없이 동작하도록 `Screen`과 `Content`를 분리함.
- `{Name}Screen`은 `hiltViewModel()`(`hilt-lifecycle-viewmodel-compose`)로 `ViewModel`을 주입받고 `collectAsStateWithLifecycle()`로 `uiState`를 구독하며 `LaunchedEffect`에서 `effect`를 수집해 스낵바 표시나 상위 화면 전환 콜백(`onNavigateToFavoriteAdd`, `onNavigateBack` 등)으로 연결함.
- `{Name}Content`는 순수 상태와 `onIntent` 콜백만 받으며, `@Preview`는 항상 ViewModel-free `Content`를 대상으로 작성함.
- 최상위 화면 간 라우팅(`메인` ↔ `즐겨찾기 추가`) 조립은 `:app`이 Jetpack Navigation 3(`NavDisplay` 및 `rememberViewModelStoreNavEntryDecorator`)으로 소유하고, `:feature`는 Navigation 3 라이브러리에 직접 의존하지 않고 이동 의도를 상위 콜백으로만 노출함. 앱 시작 시 OS 스플래시 유지(`installSplashScreen`)와 영구 저장소 손상 복구 UI(`SplashContent`) 분기는 `MainActivity`가 `SplashViewModel`과 연결해 처리하며, 메인 화면 내부의 하단 3탭(`연결`, `기록`, `설정`) 상태는 메인 화면 컨테이너가 관리함.
