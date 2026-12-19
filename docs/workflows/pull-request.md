# 일반 PR 생성 워크플로
이 문서는 `imtwol-pull-request` 스킬 호출 시 일반 작업 브랜치에서 `develop`으로 보내는 PR을 검토·검증·생성하는 절차를 정의함.

## 범위와 브랜치 준비
작업 브랜치, 기준 브랜치(`develop`), 연관 이슈를 먼저 확인하고 안전하게 분기함.
- 일반 작업 브랜치에서 `develop`으로 보내는 PR만 다루며, `develop → main` 배포 PR은 제외함. Git 권한 경계는 [Git 컨벤션](../conventions/git.md)을 따름.
- 현재 브랜치, HEAD, upstream, `origin/develop`, 작업 트리 파일, 기존 PR 여부와 연관 이슈 번호를 확인함. 이슈 번호나 대상 브랜치가 불명확하면 추측하지 않고 질문함.
- `develop`에서 시작할 경우 `git fetch origin develop` 후 fast-forward가 가능할 때만 `git merge --ff-only origin/develop`로 갱신하고 `{label}/#{issue}-{slug}` 브랜치로 분기함. 충돌하거나 fast-forward가 불가능하면 변경을 폐기하지 않고 즉시 중단해 보고함.

## 선행 리뷰와 중단 조건
PR 본문 작성 전 반드시 코드 리뷰를 먼저 수행해 차단 항목을 해소함.
- **`imtwol-code-review` 스킬을 먼저 실행**하고 [코드 리뷰 워크플로](code-review.md)에 따른 현재 PR 범위 보고서를 확인함.
- 보고서에 `상`, `컨벤션 위반`, 또는 문서 갱신 검토의 `갱신 필요` 미반영 항목이 하나라도 있으면 PR 진행을 중단하고 보완 계획·수정 승인을 요청함. 수정 후에는 영향 범위 재검증과 재리뷰로 차단 항목 해소를 확인한 뒤 재개함.
- `중`·`하`만 남아 있으면 미해결 항목의 근거와 영향을 PR 본문 `로컬 리뷰 결과`에 공개하고 진행함.

## 검증과 커밋 정리
필수 빌드·테스트 검증과 커밋 위생을 통과한 변경만 PR 후보로 확정함.
- 코드·빌드 변경 시 검증 및 push·PR 전에 [AGENTS.md](../../AGENTS.md)의 선행 포맷 적용 기준에 따라 `./gradlew spotlessApply`를 먼저 실행한 뒤 `./gradlew spotlessCheck :domain:detektMain :domain:detektTest detektDebug detektDebugUnitTest detektDebugAndroidTest :domain:test testDebugUnitTest lintDebug assembleDebug`를 실행하고, `:app`·`:feature` UI 또는 계측 테스트 변경이 포함된 경우 [AGENTS.md](../../AGENTS.md)의 계측 테스트 명령(로컬 기기·에뮬레이터 또는 원격 CI `Instrumented test`) 결과도 함께 확인함. 문서 전용 변경 시 `git diff --check` 및 내부 상대 링크·컨벤션 점검을 수행해 실제 결과를 기록하며, 검증 실패 시 PR을 중단하고 원인과 보완 방법을 보고함.
- 미커밋 변경이 있으면 [커밋 워크플로](commit.md)에 따라 사용자 승인 후 커밋하며 `review-report-*.md`와 `PR.md`는 커밋에서 제외함.
- `git rev-list --reverse develop..HEAD`의 모든 작업 커밋이 [Git 컨벤션](../conventions/git.md)의 파일 수 상한(최대 10개)을 지키는지 확인하고 초과 커밋이 있으면 중단함.
- UI 변경이 포함된 경우 Compose Preview 또는 에뮬레이터·실기기 확인 결과를 점검하고, 자동 캡처가 불가능한 환경에서는 수동 확인 경로와 조작 절차를 PR 본문에 기재함.

## PR 본문 작성과 생성
템플릿에 맞춰 로컬 `PR.md`를 작성하고 별도 사용자 승인 후 원격 push와 PR 생성을 실행함.
- PR 제목은 `[{LABEL}] {title}` 형식으로 작성함. 브랜치 접두어(없으면 주된 변경 목적)에서 [Git 컨벤션](../conventions/git.md) 레이블을 골라 영문 대문자로 표기함(예: `[DOCS] 멀티 모듈 아키텍처 및 에이전트 워크플로 추가`).
- [.github/PULL_REQUEST_TEMPLATE.md](../../.github/PULL_REQUEST_TEMPLATE.md)의 `연관 이슈`, `작업 내용`, `로컬 리뷰 결과`, `위키 갱신 여부` 구조로 루트 `PR.md`(UTF-8)를 작성함. 이슈 번호는 확인된 값만 기재하며, `위키 갱신 여부`에는 정책서·화면 정의서·아키텍처·컨벤션 문서의 갱신 판정과 반영 경로(또는 공백·보류 범위)를 기록함.
- push 직전 대상 브랜치, base(`develop`), 커밋·diff 범위, `PR.md` 제목·본문을 사용자에게 보여주고 **push 및 PR 생성에 대한 별도 승인**을 받음.
- 승인 후 브랜치를 push하고 `gh pr create --base develop --head <branch> --title "[{LABEL}] {title}" --body-file PR.md`를 실행한 뒤 `gh pr view --json title,body,url`로 인코딩과 본문 반영을 확인함. `gh` 미설치·미인증 등 도구 환경 문제로 생성할 수 없으면 루트 `PR.md`를 보존하고 수동 생성 방법을 안내함.
