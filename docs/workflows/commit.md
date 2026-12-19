# 커밋 워크플로
이 문서는 `imtwol-commit` 스킬 호출 시 작업 트리 변경을 점검·분할하고 컨벤션에 맞춰 커밋하는 절차를 정의함.

## 사전 점검과 분할
현재 브랜치와 작업 트리 상태를 확인하고 제외 파일 분리 및 단일 목적 분할을 먼저 수행함.
- `git status`와 `git diff`로 현재 브랜치, staged·unstaged·새 파일을 확인하며, 기존 사용자 변경 중 요청 범위 밖 파일은 보존하고 스테이징에 섞지 않음.
- 로컬 산출물(`review-report-*.md`, `PR.md`), 빌드 산출물, `local.properties`·키스토어 등 민감 파일이 포함되지 않았는지 확인함.
- [Git 컨벤션](../conventions/git.md)에 따라 각 커밋이 단일 목적과 변경 파일 수 기준(5개 이하 권장, 최대 10개)을 만족하는지 점검함. 11개 이상이거나 서로 다른 목적이 섞여 있으면 문서·도메인·데이터·UI 등 독립 단위로 분할 계획을 세움.

## 검증과 커밋 실행
변경 유형에 맞는 검증과 스테이징 확인을 거친 뒤 승인 범위 안에서 커밋을 생성함.
- 코드·빌드 설정(`.kt`, `.gradle.kts`) 변경이 포함된 경우 정적 분석·테스트 등 관련 검증 전에 `./gradlew spotlessApply`를 먼저 실행한 뒤 관련 검증(`./gradlew spotlessCheck :domain:detektMain :domain:detektTest detektDebug detektDebugUnitTest detektDebugAndroidTest :domain:test testDebugUnitTest` 등)을, 문서 변경이 포함된 경우 `git diff --check`와 상대 링크 점검을 수행하고 실패 시 커밋을 중단함.
- 커밋 직전 `git diff --cached --name-status --find-renames=50%`로 실제 스테이징 파일 목록과 파일 수를 최종 확인하며, 상한(10개)을 넘으면 커밋을 중단하고 분할함.
- 사용자에게 스테이징 파일 목록, 파일 수, [Git 컨벤션](../conventions/git.md) 형식의 `label: message` 커밋 메시지를 제시하고, 커밋 실행이 승인된 범위에서만 `git commit`을 수행함.
- 기존 커밋 수정(`--amend`)이나 원격 `git push`는 별도 명시적 요청 없이는 실행하지 않음.
