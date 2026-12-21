---
name: imtwol-deploy
description: imtwol 저장소의 develop에서 main으로 보내는 배포 PR을 버전 점검·템플릿 초안·승인 기반으로 준비하고 머지 후 릴리스 서명·Play 내부 테스트 자동 업로드 절차를 안내할 때 사용함.
---

# 배포 PR 준비
`develop → main` 배포 PR을 준비하고, 머지 후 `release.yml` 서명 및 `play-internal-upload.yml` 내부 테스트 자동 업로드·검증 절차를 안내함.
- [릴리스 워크플로](../../../docs/workflows/release.md)와 [배포 PR 템플릿](../../../.github/PULL_REQUEST_TEMPLATE/deploy.md)을 읽고 절차를 그대로 적용함.
- `origin/main`·`origin/develop`을 최신화한 뒤 [BuildConfig.kt](../../../buildSrc/src/main/kotlin/com/imeanttobe/wol/config/BuildConfig.kt)의 `APPLICATION_VERSION_CODE`·`APPLICATION_VERSION_NAME` 증가 여부와 `main..develop` 변경 목록을 확인함.
- 배포 PR 템플릿 구조로 루트 `PR.md`를 작성하고 제목(`[DEPLOY] v<versionName> (<versionCode>)`), base(`main`), head(`develop`), `--label deploy` 명령을 제시해 별도 사용자 승인 후에만 PR을 생성함.
- PR 생성 후에는 `main`의 `Android CI` 통과 확인, `release.yml` 수동 실행 및 Draft GitHub Release 확인, `play-internal-upload.yml` 수동 실행을 통한 내부 테스트 업로드·실기기 검증 및 Play Console 승격 체크리스트를 안내함.
