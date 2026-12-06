# Paper 채팅 이벤트(io.papermc.paper.event.player.AsyncChatEvent) — 2026-12-05

전에는 Paper 의 새 채팅 이벤트가 던지는 껍데기라 리스너 등록 때 건너뛰고 경고만 남았다(채팅 서식 플러그인 대부분이 이 이벤트를 쓴다).

## 순서 (Paper ChatProcessor·ImprovedChatDecorator 와 같게)
1. 서명 확인 → `AsyncChatDecorateEvent`(채팅 실행기 스레드). 결과가 서명 안 된 내용, 취소면 꾸미지 않음.
2. Furnace `AsyncChatEvent` = 옛 Bukkit `AsyncPlayerChatEvent` 처리기 전부(MONITOR 까지).
3. 새 Paper `AsyncChatEvent` — 옛 이벤트의 취소·내용·서식(렌더러)·받는 사람을 이어받는다. 처리기가 있으면 동기 `ChatEvent`(낡음)를 주 스레드에서 돌리고 기다린다.
4. 바꾼 값은 Furnace 이벤트로 되돌려 서버가 보낸다.

서버는 `api.internal.ChatInternals`(뒷단계·꾸밈 훅)로 3단계를 2단계 뒤에 끼운다 — Furnace 버스 우선순위만으로는 "옛 처리기 전부 뒤"를 만들 수 없다.

## Paper 와 다른 점 (남은 것)
- 렌더러를 바꾼 채팅: Paper 는 서명 채팅(채팅 타입 `paper:raw`, Paper 내장 데이터팩)에 줄을 서명 안 된 내용으로 싣는다. Furnace 는 그 줄을 시스템 메시지로 보낸다(기존 Furnace 렌더러 경로). 화면 글은 같고 서명 표시·신고·"이 사람 숨기기"가 다르다. 같게 하려면 `paper:raw` 를 레지스트리 동기화에 넣어야 한다(모든 접속에 보이는 변화).
- 같은 이유로 `paper:raw` 를 채팅 타입으로 넘긴 `sendMessage(…, ChatType.Bound)` 는 내용 그대로 시스템 메시지.
- viewers 에서 콘솔을 빼도 콘솔 로그는 남는다(Paper 는 안 남김).
- `AsyncChatCommandDecorateEvent` 는 클래스만 있고 서버가 명령 인자를 꾸미지 않아 불리지 않는다. Bukkit 동기 `PlayerChatEvent` 도 아직 없다.

## CraftPlayer
- `sendMessage(Component, ChatType.Bound)` = disguised_chat(채팅 모두 보기 설정일 때만), 모르는 채팅 타입은 Paper getHolderOrThrow 와 같은 IllegalStateException.
- `sendMessage(SignedMessage, Bound)`: 채팅 이벤트의 `signedMessage()` 면 서명 채팅 그대로, 시스템 메시지면 위장 채팅, 남의 것은 Adventure 기본(무시).
- `deleteMessage(Signature)`: 256바이트가 아니면 "Invalid message signature size".
