---
name: imtwol-deploy
description: imtwol 저장소의 develop에서 main으로 보내는 배포 PR을 버전 점검·템플릿 초안·승인 기반으로 준비하고 머지 후 릴리스 서명·Play 내부 테스트 자동 업로드 절차를 안내할 때 사용함.
---

# 배포 PR 준비
`develop → main` 배포 PR을 준비하고, 머지 후 `release.yml` 서명 및 `play-internal-upload.yml` 내부 테스트 자동 업로드·검증 절차를 안내함.
- [릴리스 워크플로](../../../docs/workflows/release.md)와 [배포 PR 템플릿](../../../.github/PULL_REQUEST_TEMPLATE/deploy.md)을 읽고 절차를 그대로 적용함.
- `origin/main`·`origin/develop`을 최신화해 `origin/main..origin/develop`의 배포 PR 변경 목록과 [BuildConfig.kt](../../../buildSrc/src/main/kotlin/com/imeanttobe/wol/config/BuildConfig.kt)의 버전 값을 확인함.
- Play Console의 직전 정식 버전과 그 배포 커밋을 기준으로 `origin/develop`까지의 누적 변경을 확인함. [버전 관리 규칙](../../../docs/workflows/release.md#버전-관리-규칙)에 따라 다음 `versionName`·`versionCode`와 선정 근거를 제안하고, 첫 정식 출시인지 같은 출시 후보의 재빌드인지 확인함. Play Console 이력을 직접 확인할 수 없으면 확인이 필요한 버전이나 코드를 사용자에게 명시함.
- 배포 PR 템플릿 구조로 루트 `PR.md`를 작성하고 제목(`[DEPLOY] v<versionName> (<versionCode>)`), base(`main`), head(`develop`), `--label deploy` 명령을 제시해 별도 사용자 승인 후에만 PR을 생성함.
- PR 생성 후에는 `main`의 `Android CI` 통과 확인, `release.yml` 수동 실행 및 Draft GitHub Release 확인, `play-internal-upload.yml` 수동 실행을 통한 내부 테스트 업로드·실기기 검증 및 Play Console 승격 체크리스트를 안내함.
