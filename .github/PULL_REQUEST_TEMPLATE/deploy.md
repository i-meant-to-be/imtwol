# 🚀 배포 정보
이번 `develop → main` 배포 PR의 대상 버전과 기준 파일을 기록함.
- **배포 대상**: `develop` → `main`
- **버전**: `v` (`versionCode = `)
- **기준 파일**: `buildSrc/src/main/kotlin/com/imeanttobe/wol/config/BuildConfig.kt`

# 📝 포함된 변경 요약
`git log --oneline origin/main..origin/develop` 기준으로 이번 배포에 포함되는 주요 변경과 PR을 정리함.
- (변경 항목을 여기에 기재함)

# ✅ 출시 전 점검
머지 전에 버전 증가, 출시 노트, 권한 및 필수 체크 통과 상태를 확인함.
- [ ] `BuildConfig.kt`의 `APPLICATION_VERSION_CODE` 증가 및 `APPLICATION_VERSION_NAME` 갱신 완료 (첫 배포 제외)
- [ ] `ko` / `en` Play Console 출시 노트 초안 준비 완료
- [ ] `AndroidManifest.xml` 권한 선언 변동 여부 확인 완료
- [ ] 개인정보처리방침 문서 및 스토어 URL 정합성 확인 완료
- [ ] `Build and test`, `Instrumented test`, `Verify develop source branch` 필수 체크 통과

# ⏭️ 머지 후 후속 작업
`main` 머지 이후 릴리스 빌드·서명과 Google Play 내부 테스트 자동 업로드 및 실기기 검증을 순서대로 수행함.
- [ ] `main` 브랜치의 `Android CI`(`Build and test`, `Instrumented test`) 통과 확인
- [ ] GitHub Actions에서 `Android Release AAB`(`release.yml`)를 `main` 기준으로 수동 실행하고 Draft GitHub Release(`v<versionName>-<versionCode>`)·`release-metadata.json` 확인
- [ ] GitHub Actions에서 `Google Play Internal Upload`(`play-internal-upload.yml`)를 `main` 기준으로 수동 실행해 내부 테스트 트랙 반영 확인
- [ ] 내부 테스트 실기기 설치 후 실제 LAN WoL 송신, 즐겨찾기 저장·재전송, 업데이트 후 데이터 유지 확인 및 Draft Release 발행 (정식 출시는 Play Console에서 동일 번들 승격)
