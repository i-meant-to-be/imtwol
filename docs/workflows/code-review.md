# 코드 리뷰 워크플로
이 문서는 `imtwol-code-review` 스킬 호출 시 PR·브랜치·작업 트리 변경을 검토하고 로컬 보고서를 작성하는 절차를 정의함.

## 호출과 범위
검토 대상 범위를 먼저 확정한 뒤 코드·Git 상태를 변경하지 않고 리뷰를 수행함.
- 리뷰 대상 PR, 브랜치 또는 diff가 명시되면 해당 대상을, 없으면 현재 브랜치의 `develop` 대비 커밋과 작업 트리의 staged·unstaged·새 파일을 함께 검토함.
- 기본 호출은 루트 로컬 보고서(`review-report-yyyy-mm-dd.md`) 작성까지 포함하며, 명시적 읽기 전용 요청 시에는 파일을 생성하지 않고 답변으로만 보고함.
- 대상이나 기준 브랜치가 불명확하면 추측하지 않고 사용자에게 확인하며, `develop → main` 배포 PR은 대상에서 제외함.

## 검토 절차
정책·화면·아키텍처·컨벤션 계약과 실제 diff, 반례, 검증 결과를 대조해 발견 사항을 분류함.
- [기능 정책서](../wiki.md), 관련 `docs/screens/*.md`, [아키텍처 가이드](../ARCHITECTURE.md) 및 `docs/architecture/*.md`, 적용 대상 `docs/conventions/*.md`([문서](../conventions/docs.md), [Git](../conventions/git.md), [디자인](../conventions/design.md), [UX 라이팅·국제화](../conventions/ux-writing-i18n.md))를 실제 코드와 대조함.
- 독립 문맥 서브에이전트를 사용할 수 있으면 독립 리뷰를 수행해 구현 세션의 판단과 대조하고, 불가능하면 같은 세션에서 원본 요구사항과 diff를 다시 열어 재검토한 뒤 검토 방식(`독립 리뷰` / `같은 세션 재검토`)을 기록함.
- PR·브랜치 리뷰 시 `git rev-list --reverse <base>..<head>`의 각 커밋을 `git show --first-parent --diff-merges=first-parent --format= --name-status --find-renames=50% <SHA>`로 조회해 [Git 컨벤션](../conventions/git.md)의 커밋당 파일 수 상한(최대 10개)을 점검함. 상한 초과 커밋은 `컨벤션 위반`에 SHA·파일 수·분할안을 기록함.
- 입력(`Intent`)부터 UseCase·데이터 소스(UDP·로컬 저장)·단일 `UiState` 통째 갱신·일회성 `Effect`·모듈 의존성 및 권한 경계까지 추적함.
- 잘못된 MAC·포트 입력, 전송 연타 시 중복 송신·등록, 선택 즐겨찾기 삭제 후 폴백, 저장소 오류 시 폴백 등 변경과 직결된 반례를 구성하고 단위 테스트 검증 여부를 확인함.
- 실행 가능 범위에서 Gradle 검증(`./gradlew spotlessCheck`, `./gradlew :domain:detektMain :domain:detektTest detektDebug detektDebugUnitTest detektDebugAndroidTest`, `./gradlew :domain:test testDebugUnitTest`, `./gradlew lintDebug`, `./gradlew assembleDebug`, `:app`·`:feature` UI·계측 테스트 변경 시 [AGENTS.md](../../AGENTS.md)의 계측 테스트 명령, 문서 전용 변경 시 `git diff --check`)을 실행하고 명령·결과·미실행 사유를 기록함.
- 발견 사항은 `상`(핵심 기능·데이터·보안·사용자 흐름 파손), `중`(제한된 경로 오류·유의미한 회귀 위험), `하`(경미한 결함·개선 사항), `컨벤션 위반`(정책·아키텍처·문서·Git 계약 위반)으로 분류하고 파일·위치, 근거, 발생 조건, 영향, 권장 조치를 기재함.

## 문서 갱신 검토
코드 변경에 따른 소유 문서 동기화 여부를 표준 판정으로 기록함.
- 변경 전후의 도메인 정책, 화면 구조·의도, 모듈·MVI 계약을 대조해 `갱신 완료`, `갱신 필요`, `갱신 불필요`, `문서화 공백`, `판단 보류` 중 하나로 판정하고 근거를 남김.
- 반영된 문서는 상대 링크 유효성, 제목 요약·리스트 형식, 중복 여부를 [문서 작성 컨벤션](../conventions/docs.md)으로 함께 검토함.
- 확정 정책이나 아키텍처 계약과 직접 충돌하는 문서 갱신 누락은 `컨벤션 위반`으로 분류함. `문서화 공백`(아직 확정 전인 기술 영역 등)은 차단 항목으로 올리지 않고 공백 범위만 기록함.

## 로컬 보고서 작성
검토 결과를 한국 시간 기준 루트 `review-report-yyyy-mm-dd.md`에 기록하고 로컬 산출물로 관리함.
- 대상, 기준 커밋·diff, 검토 방식, 요약, 분류별 발견 사항, 문서 갱신 검토 판정, 실행·미실행 검증, 잔여 위험을 기록하며 발견 사항이 없으면 그 사실과 검토 한계를 명시함.
- 같은 날 보고서가 이미 있으면 기존 사용자 작성 내용을 보존하고 `<!-- imtwol-code-review:start -->`와 `<!-- imtwol-code-review:end -->` 자동 구간만 갱신함.
- 보고서는 커밋·push 및 리뷰 대상에서 제외하며, PR 준비 시 [PR 생성 워크플로](pull-request.md)의 `로컬 리뷰 결과`와 `위키 갱신 여부` 작성 근거로 연계함.
