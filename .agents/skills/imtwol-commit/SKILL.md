---
name: imtwol-commit
description: imtwol 저장소의 변경 사항을 점검·분할하고 Git 컨벤션(단일 목적, 파일 수 상한, label: message 형식)에 맞춰 안전하게 커밋할 때 사용함.
---

# 커밋
작업 트리 변경을 검증하고 저장소 컨벤션에 맞는 단위로 커밋을 생성함.
- [커밋 워크플로](../../../docs/workflows/commit.md)와 [Git 컨벤션](../../../docs/conventions/git.md)을 읽고 적용함.
- 로컬 산출물·민감 파일을 제외하고 커밋당 변경 파일 수(5개 이하 권장, 최대 10개)와 단일 목적 원칙을 검증함.
- 스테이징 목록과 `label: message` 커밋 메시지를 확인한 뒤 승인된 범위에서만 커밋하며 임의로 push하지 않음.
