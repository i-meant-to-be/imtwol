---
name: imtwol-icon
description: imtwol에서 사용자가 그린 Figma 아이콘 노드를 24dp로 다듬어 아이콘 테이블에 등록하고 Android Vector Drawable XML로 저장하거나, 기존 아이콘의 표와 리소스를 동기화할 때 사용함.
---

# 손그림 아이콘 등록
사용자가 제공한 Figma 노드별로 편집 가능한 아이콘과 같은 형태의 앱 리소스를 한 쌍으로 관리함.
- [아이콘 워크플로](../../../docs/workflows/icon.md)와 [디자인 컨벤션](../../../docs/conventions/design.md#아이콘)을 적용함.
- 기본 산출물은 표의 한 행과 `feature/src/main/res/drawable/ic_*.xml` 한 파일이며, 사용자가 지정한 작업 범위를 우선함.
- 원본과 확정된 코드명을 기준으로 추가·수정·부분 완료 상태를 구분하고, Figma와 Android 검증 결과를 각각 보고함.
