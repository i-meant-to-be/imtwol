# Google Play 스토어 등록정보
이 문서는 `imtwol`의 Google Play 스토어 공개 텍스트 등록정보(영어 기본·한국어)의 단일 기준점임.

## 관리 원칙
스토어 문구와 실제 앱 동작의 불일치를 막기 위해 저장소를 먼저 수정한 뒤 Play Console(또는 Google Play Developer API)에 반영함.
- **글자 수 제한**: 앱 이름 최대 30자, 간단한 설명 최대 80자, 자세한 설명 최대 4,000자(Play Console 기준).
- **지원 언어**: 영어(`en-US`)를 기본값으로 두고 한국어(`ko-KR`)를 함께 관리함.
- **서식 주의**: Play Console은 Markdown 문법을 렌더링하지 않으므로 아래 코드 블록의 평문 본문을 그대로 복사·반영함.
- **동기화 기준**: 앱 정책이나 기능([wiki.md](../../docs/wiki.md))이 변경·추가·삭제되어 스토어 안내 문구와 달라지면 이 문서도 반드시 함께 갱신함.
- **출시 점검 연계**: 배포 PR 및 업로드 전 [release.md](../../docs/workflows/release.md)의 Play Console 출시 점검 항목에서 최신성을 확인함.

## English (Default / `en-US`)
영어 기본 등록정보이며, 별도 번역이 없는 언어에는 Google Play가 자동 번역 또는 기본 등록정보를 표시할 수 있음.

### 앱 이름 (30 / 30자)
브랜드 문구와 대문자 표기를 정돈한 기본 앱 이름임.
```text
imtwol: I meant to wake on LAN
```

### 간단한 설명 (77 / 80자)
원탭 WoL 전송과 가볍고 빠른 성격을 요약한 문구임.
```text
Wake your desktop with a single tap. Fast, lightweight Wake-on-LAN (WoL) app.
```

### 자세한 설명 (2,909 / 4,000자)
주요 기능과 단방향 송신·사전 설정 안내를 담은 본문임.
```text
imtwol (I meant to wake my desktop on LAN) is a fast, lightweight Wake-on-LAN (WoL) app built for waking your PC or home server with a single tap.

No clutter, no accounts, no cloud sync—just minimal input, one-tap wake, and reliable local device management.

KEY FEATURES

• One-Tap Wake
Select your saved device and send a standard Wake-on-LAN magic packet with a single tap on the main connect button.

• Quick Direct Input
Send a wake request by entering the device's MAC address (auto-formatted as you type). Optionally specify an IPv4 address or domain/DDNS (defaults to your local broadcast address), custom port (defaults to 9), and an alias. You can also save it as a favorite while sending.

• Favorites Management & Local Backup
Save up to 30 devices you wake often. Sort by recently used, date added, or alias. Wake, edit, or delete favorites anytime with instant undo. When switching devices, use a local JSON file to transfer favorites and their schedule settings. Imported schedules stay off until you turn them on.

• Scheduled Wake & Result Notifications
Set optional wake times and repeat days for any favorite to send Wake-on-LAN magic packets automatically on schedule using exact alarms. Receive optional on-device notifications for scheduled wake success or failure, and tap a notification to open Recent History.

• Recent History
Automatically saves up to 100 successful wake requests and merges duplicate targets so your list stays clean. Resend with one tap, promote any history item to Favorites, or undo accidental deletions.

• Local-Only WoL Data & Ad Controls
All your favorites, schedules, history, and app preferences stay on your device with no login or developer servers. Small banner ads support development and can be turned off for free anytime in Settings.

• Themes & Languages
Choose between System, Light, and Dark themes, and switch between English and Korean directly inside the app.

• Built-in Troubleshooting Guide
Includes a practical checklist for PC BIOS/UEFI, network adapter settings, local Wi-Fi vs. remote DDNS/port forwarding, and scheduled wake setup.

GOOD TO KNOW

• imtwol sends one-way (fire-and-forget) WoL magic packets and does not check whether the target computer is currently online or powered on.
• Wake-on-LAN must be enabled in your target PC's BIOS/UEFI and OS network adapter settings.
• Waking a device on a local network requires your phone to be connected to the same Wi-Fi/local network. Waking over the internet requires router configuration (DDNS, port forwarding, and ARP binding).
• Scheduled wake is optional per favorite, requires exact alarm permission on Android 12 and later, and depends on your device's network connection and battery optimization settings at the scheduled time.
• You can disable ads for free in Settings > Show ads, and manage regional ad privacy choices in Settings > Ad privacy options where applicable.
```

## 한국어 (`ko-KR`)
한국어 기기에 노출되는 등록정보임.

### 앱 이름 (28 / 30자)
영문 브랜드명과 `WoL` 검색 키워드를 결합한 앱 이름임.
```text
imtwol: 원탭 Wake on LAN (WoL)
```

### 간단한 설명 (43 / 80자)
원탭 WoL 전송과 가볍고 안전한 성격을 요약한 문구임.
```text
원탭으로 내 데스크톱을 깨우는 가볍고 안전한 Wake-on-LAN(WoL) 앱
```

### 자세한 설명 (1,632 / 4,000자)
주요 기능과 단방향 송신·사전 설정 안내를 담은 본문임.
```text
imtwol(I meant to wake my desktop on LAN)은 자주 사용하는 PC나 홈 서버를 탭 한 번으로 깨울 수 있는 가볍고 간편한 Wake-on-LAN(WoL) 앱입니다.

복잡한 설정이나 계정 로그인 없이, 최소한의 입력과 원탭 전송에 집중해 매일 빠르게 사용할 수 있습니다.

주요 기능

• 원탭 WoL 전송
즐겨찾기에 등록한 장비를 선택하고 하단 대형 연결 버튼 한 번으로 표준 WoL 매직 패킷을 즉시 보냅니다.

• 간편한 직접 입력
MAC 주소(입력 시 두 자리 단위 하이픈 자동 서식)만 입력해도 바로 전송할 수 있습니다. 필요에 따라 IPv4 또는 도메인(DDNS, 미입력 시 로컬 브로드캐스트 자동 사용), 포트(기본값 9), 별칭을 지정하고 전송과 동시에 즐겨찾기에 추가할 수 있습니다.

• 즐겨찾기 관리 및 파일 백업
자주 깨우는 장비를 최대 30개까지 등록하고 최근 사용 순, 등록 순서, 별칭 순서로 정렬할 수 있습니다. 목록에서 바로 원탭 전송하거나 패킷 전송 없이 단독으로 등록·수정·삭제(실행 취소 지원)할 수 있습니다. 기기를 바꿀 때 JSON 파일로 즐겨찾기와 예약 설정을 옮길 수 있습니다. 불러온 예약은 직접 켜기 전까지 꺼져 있습니다.

• 즐겨찾기 예약 전송 및 결과 알림
즐겨찾기마다 원하는 실행 시각과 반복 요일을 지정해 매직 패킷을 자동으로 전송할 수 있습니다. 예약 실행 성공·실패 결과를 기기 알림으로 받아볼 수 있으며, 알림을 탭하면 최근 기록으로 바로 이동합니다.

• 최근 기록
전송에 성공한 기록을 최대 100개까지 자동 저장하며, 같은 대상은 중복 생성하지 않고 최신 시각으로 깔끔하게 병합합니다. 원탭 재전송, 즐겨찾기 승격, 삭제 직후 실행 취소를 지원합니다.

• 기기 내부 전용 WoL 저장 및 무료 광고 끄기
즐겨찾기, 예약 설정, 최근 기록, 설정 등 모든 WoL 데이터는 회원가입이나 개발자 서버 전송 없이 기기 내부에만 저장됩니다. 운영을 위한 소형 배너 광고는 설정에서 원할 때 무료로 끌 수 있습니다.

• 테마 및 언어 설정
시스템 설정 따름, 라이트, 다크 테마와 한국어·영어 앱 내 언어 전환을 지원합니다.

• 문제 해결 가이드 내장
PC BIOS/UEFI, 랜카드 설정, 내부 Wi-Fi 브로드캐스트와 외부 DDNS·포트포워딩, 예약 전송 점검 체크리스트를 앱 안에서 바로 확인할 수 있습니다.

이용 전 참고 사항

• imtwol은 표준 WoL 매직 패킷을 단방향으로 송신하며, 대상 PC의 현재 전원이나 온라인 상태는 확인하지 않습니다.
• 정상 작동을 위해 대상 PC의 BIOS/UEFI 및 운영체제 랜카드 설정에서 Wake-on-LAN 기능이 켜져 있어야 합니다.
• 로컬 네트워크에서 깨우려면 스마트폰이 같은 Wi-Fi/내부망에 연결되어 있어야 하며, 외부 네트워크에서 깨우려면 공유기 설정(DDNS, 포트포워딩, ARP 바인딩)이 필요합니다.
• 예약 전송은 즐겨찾기별로 직접 켤 때만 동작하며, Android 12 이상에서는 정확한 알람 권한이 필요하고 실행 시점의 네트워크 연결과 기기 배터리 최적화 설정의 영향을 받을 수 있습니다.
• 설정 > 광고 표시에서 언제든 무료로 광고를 끌 수 있으며, 동의 관리 대상 지역에서는 설정 > 광고 개인정보 옵션에서 동의 선택을 변경할 수 있습니다.
```

## Play Console 권한·정책 심사 참고
정확한 알람 및 예약 기능 관련 권한 사용 목적과 데이터 보안 심사 대응 기준을 요약함.
- **`SCHEDULE_EXACT_ALARM`**: 사용자가 즐겨찾기별로 예약 전송을 직접 켤 때만 사용하는 opt-in 핵심 기능이며, 지정 시각 정시 WoL 매직 패킷 송신 목적상 부정확 알람 폴백을 두지 않음.
- **`RECEIVE_BOOT_COMPLETED`**: 기기 재부팅 후 기기 내부에 저장된 활성 예약 알람을 자동 복구하는 용도로만 사용함.
- **`POST_NOTIFICATIONS`**: Android 13 이상에서 예약 실행 성공·실패 결과 알림을 표시하는 선택 권한이며, 미허용 시에도 예약 실행은 정상 동작하고 알림만 생략함.
- **`ACCESS_LOCAL_NETWORK`**: Android 17 이상에서 로컬 네트워크 브로드캐스트·사설 IP 대상으로 매직 패킷을 송신하기 위해 사용함.
- **데이터 보안(Data Safety) 기준**: 즐겨찾기 예약 설정은 기기 내부에만 저장되며 개발자 서버로 수집·전송하지 않음(광고 표시 ON 시 Google AdMob·UMP SDK 처리 범위는 기존과 동일).
