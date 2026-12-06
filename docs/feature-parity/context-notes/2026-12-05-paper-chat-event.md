# Paper 채팅 이벤트(io.papermc.paper.event.player.AsyncChatEvent) — 2026-12-05

전에는 Paper 의 새 채팅 이벤트가 던지는 껍데기라 리스너 등록 때 건너뛰고 경고만 남았다(채팅 서식 플러그인 대부분이 이 이벤트를 쓴다).

## 순서 (Paper ChatProcessor·ImprovedChatDecorator 와 같게)
1. 서명 확인 → `AsyncChatDecorateEvent`(채팅 실행기 스레드). 결과가 서명 안 된 내용, 취소면 꾸미지 않음.
2. Furnace `AsyncChatEvent` = 옛 Bukkit `AsyncPlayerChatEvent` 처리기 전부(MONITOR 까지). 그 뒤 낡은 동기 `PlayerChatEvent` 처리기가 있으면 그 결과(서식·내용·받는 사람·취소)로 주 스레드에서 내고 기다린다(12-06). 서식은 옛 서식으로 만든 렌더러에서 되찾고, 다른 렌더러면 기본 서식으로 보인다. `setPlayer` 로 바꾼 보낸 사람은 반영하지 않는다.
3. 새 Paper `AsyncChatEvent` — 옛 이벤트의 취소·내용·서식(렌더러)·받는 사람을 이어받는다. 처리기가 있으면 동기 `ChatEvent`(낡음)를 주 스레드에서 돌리고 기다린다.
4. 바꾼 값은 Furnace 이벤트로 되돌려 서버가 보낸다.

서버는 `api.internal.ChatInternals`(뒷단계·꾸밈 훅)로 3단계를 2단계 뒤에 끼운다 — Furnace 버스 우선순위만으로는 "옛 처리기 전부 뒤"를 만들 수 없다.

## 렌더러를 바꾼 채팅 = Paper 처럼 서명 채팅 (paper:raw)
- Paper 는 내장 데이터 팩 `paper`(늘 켜짐·맨 위 고정, 제목 "paper", pack_format 41)에 채팅 타입 `paper:raw`(내용만 "%s")를 둔다. Furnace 도 같은 팩을 코드로 싣는다(`PackRepository.paperPack`).
  그래서 `/datapack list`·level.dat 의 켜진 팩에 `paper` 가 보이고, 채팅 타입 레지스트리가 데이터 팩에서 읽힌다(`DynamicRegistries.DATA_DRIVEN` 에 chat_type).
  순서는 ResourceLocation 순(경로 먼저)이라 `paper:raw` 가 `msg_command_outgoing` 과 `say_command` 사이 — Paper 와 같다(클라이언트는 받은 순서로 번호를 매긴다).
- 렌더러가 있으면 받는 사람마다 그 줄을 서명 안 된 내용으로 실은 서명 채팅(채팅 타입 paper:raw)을 보낸다. `chat.unsigned-as-system` 이 켜졌거나 paper:raw 가 없으면(데이터 팩 없는 시험 서버) 예전처럼 시스템 메시지.
- 함정: 시험 서버는 데이터 팩을 읽지 않는다 — 시험은 서버를 띄운 뒤 `RegistrySet.install(current().withExtras(paper:raw))`(시작이 RegistrySet 을 다시 건다).

## Paper 와 다른 점 (남은 것)
- viewers 에서 콘솔을 빼도 콘솔 로그는 남는다(Paper 는 안 남김).
- `AsyncChatCommandDecorateEvent` 는 클래스만 있고 서버가 명령 인자를 꾸미지 않아 불리지 않는다.
- 데이터 팩이 더한 다른 채팅 타입은 레지스트리에는 오르지만 서버 장식(`ChatType`)은 바닐라 7개+paper:raw 만 안다 — 플러그인이 그 타입으로 보내면 "Missing key" 예외.

## CraftPlayer
- `sendMessage(Component, ChatType.Bound)` = disguised_chat(채팅 모두 보기 설정일 때만), 모르는 채팅 타입은 Paper getHolderOrThrow 와 같은 IllegalStateException.
- `sendMessage(SignedMessage, Bound)`: 채팅 이벤트의 `signedMessage()` 면 서명 채팅 그대로, 시스템 메시지면 위장 채팅, 남의 것은 Adventure 기본(무시).
- `deleteMessage(Signature)`: 256바이트가 아니면 "Invalid message signature size".
