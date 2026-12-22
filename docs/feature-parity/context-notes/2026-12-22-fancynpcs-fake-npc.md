# 월드 밖 엔티티(NPC 플러그인)의 길 — 2026-12-22

FancyNpcs 2.9.2.334 의 NPC 가 오류 없이 안 보였다. 월드에 넣지 않는 `new ServerPlayer(...)` 를 접속한 플레이어처럼 다뤄 `setPos` 가
`UnsupportedNmsCall` 을 던졌고, 플러그인의 전용 실행기(`FancyNpcs-Npcs`)가 그 예외를 삼켰다.

## 함정
- **로그가 깨끗해도 예외가 없는 것이 아니다.** 플러그인이 제 실행기에서 `Future` 를 버리면 아무것도 안 찍힌다. JFR 로 잡는다:
  `-XX:StartFlightRecording=...,jdk.JavaExceptionThrow#enabled=true` 뒤 `jfr print --json --events jdk.JavaExceptionThrow`.
- 월드 밖 객체는 주인 region 이 없다. 가짜 플레이어는 `Entity#furnaceOwnEdit`/`furnaceOwnData`(ServerPlayer 만 덮음), 그 밖의 엔티티는
  `Entity.Detached` 가 받는다. 새 필드 쓰기·읽기를 더할 때 두 갈래를 다 본다.
- 이식 줄(`.ports`, `check=entity`)의 게터는 월드 밖 객체에서 던진다. 패킷 생성자가 읽는 게터(`onGround`)는 손 본문이어야 한다.
- FancyNpcs 는 저장된 NPC 를 켜진 지 100틱 뒤에 읽는다. 그보다 먼저 만든 NPC 는 사라진다(시험 때 접속 뒤 8초 기다린다).
- FancyNpcs 는 `invisible` 이고 보일 것(장비·발광)이 없는 NPC 는 일부러 스폰하지 않는다(버그 아님).

## 확인
봇(mineflayer 4.39)으로: 플레이어·주민 NPC 스폰, 재접속 뒤 다시 보임, 앉기(글자 표시 + 승객 패킷), 손 장비, 발광·자세·이름 표시.
시험은 `NmsFakeNpcTest`. 실제 클라이언트 화면은 확인하지 않았다.
