# 채팅 서명과 플레이어 되살리기·내보내기·접속시키기 shim 설계 (2026-12-23)

앞 묶음(PR 1504, `docs/feature-parity/context-notes/2026-12-23-server-connection.md`)이 "설계가 필요하다"고 남긴 두 뿌리다.
Paper 1.21.1 서버의 바이트코드 순서를 읽고 정했다. 여기에는 순서와 규칙만 적고 원문 코드는 옮기지 않는다.

## 1. 풀리는 것 (기준 `81d226179`, 던짐 988 / 58,537)

| 묶음 | 메서드 | 수 |
|---|---|---|
| 채팅 서명 | `SignedMessageBody$Packed` 8 + `SignedMessageBody#pack`, `PlayerChatMessage#withUnsignedContent`, `OutgoingChatMessage$Player#sendToPlayer` 2, `MessageArgument` 4, `ServerGamePacketListenerImpl` 10, `ServerPlayer#setChatSession` | 27 |
| 되살리기 | `PlayerList#respawn` 2, `ServerPlayer#reset`·`restoreFrom`, `Entity#restoreFrom`, `ServerPlayerGameMode#setLevel` | 6 |
| 내보내기 | `PlayerList#remove` 2, `ServerGamePacketListenerImpl#onDisconnect` 2·`removePlayerFromWorld` 2 | 6 |
| 접속시키기 | `PlayerList#placeNewPlayer`·`onPlayerJoinFinish`·`canPlayerLogin`, `ServerGamePacketListenerImpl#switchToConfig`, `DebugConfigCommand` 2 | 6 |

플러그인 100개의 수요표에 이 메서드를 직접 부르는 것은 없다. 대신 같은 길을 지나는 `player.spigot().respawn()` 과
`PlayerRespawnEvent` 는 아주 흔하다. 그래서 shim 만 잇지 않고 그 길 자체를 Paper 와 맞춘다.

## 2. 견주다 찾은 지금 서버의 차이 (이 묶음에서 고친다)

1. `PlayerRespawnEvent` 에서 되살아날 곳을 **다른 월드**로 바꾸면 월드가 무시되고 좌표만 쓰였다(로비로 보내는 플러그인이 깨진다).
2. 엔드 크레딧 뒤의 되살리기에서 `PlayerRespawnEvent` 를 부르지 않았다.
3. 그 이벤트의 까닭(`DEATH`·`END_PORTAL`·`PLUGIN`)과 깃발이 없었다.
4. 다른 차원에서 되살아날 때 이벤트가 이미 새 월드로 바뀐 뒤에 불렸다(Paper 는 옛 월드에 있는 채로 부른다).
5. `spigot().respawn()` 이 나중에 끝나, 바로 뒤의 `teleport()`·위치 읽기가 Paper 와 달랐다.
6. 보낸 사람이 숨겨진(`hidePlayer`) 받는 이에게도 서명 채팅을 보냈다. Paper 는 서명 없는 채팅(disguised)으로 보낸다 —
   클라이언트는 탭 목록에 없는 사람의 서명 채팅을 오류로 보여 준다.
7. 도배 셈에서 빼는 글머리(spigot.yml `commands.spam-exclusions`, 기본 `/skill`)를 보지 않았다.

## 3. 채팅 서명

**값의 주인은 서버 하나(`PlayerChatState`)다.** 껍데기의 칸은 사본이 아니라 그 값을 보는 창이다.

- 해독기·본 메시지 검증기·서명 기억·채팅 사슬 칸은 서버 값으로 이어지는 하위 클래스를 돌려준다(`compat.nms.NmsChatSigning`).
  그러면 이 칸을 읽는 Paper 몸통(서명 풀기, 명령 인자 서명 모으기 …)은 복사한 그대로 산다.
- **보내기만은 몸통을 복사하지 않는다.** Paper 는 서명 기억을 잠그고 "줄이기 → 보내기 → 기억하기" 를 한 번에 한다. 서버는 같은 일을
  `PlayerChatState` 의 잠금 안에서 하므로, 복사한 몸통이 다른 잠금을 쥐면 서버가 보내는 채팅이 사이에 끼어 클라이언트와 기억이 어긋나고
  접속이 끊긴다. 그래서 `sendPlayerChatMessage`·`addPendingMessage` 는 서버의 그 길을 부른다.
- 세션은 Paper 처럼 두 칸이다: 해독에 쓰는 것(연결)과 탭 목록에 알리는 것(플레이어). `setChatSession` 은 뒤의 것만 바꾼다.
- 세션 바꾸기(`resetPlayerChatState`)와 도배 셈(`detectRateSpam`)도 서버의 그 일을 부른다.

스레드: 해독기는 채팅 사슬의 차례에서만 쓴다(서버 규칙 그대로). 나머지는 잠금 안이라 아무 스레드에서나 부른다.

## 4. 연결 넘겨받기 — 부른 자리에서 끝내기

Paper 는 주 스레드 하나가 플레이어와 연결을 같이 가진다. Furnace 는 연결 상태를 그 접속의 네트워크 스레드가, 플레이어를 region 이 가진다.
부른 자리에서 끝내려면 부른 스레드가 둘 다 잠깐 가져야 한다. region 쪽은 이미 빌리기(`RegionBorrow`)가 있다. 연결 쪽에 짝을 만든다.

`ConnectionHandler.runHere(work)` — 서버 스레드가 이 연결의 일을 넘겨받아 그 자리에서 work 를 하고 돌려준다.

1. 이미 이 스레드가 맡은 일 안이면(접속·퇴장·되살아나기 이벤트 처리기) 바로 한다.
2. 아니면 네트워크 스레드에 청하고 기다린다. 네트워크 스레드는 하던 일을 마치고 연결을 "맡긴 상태"로 바꾼 뒤 깨운다.
   그동안 온 패킷은 지금처럼 모아 두었다가 돌려받은 뒤 온 순서대로 처리한다.
3. 기다림에는 한도가 있다. 다른 일에 이미 맡겨져 있거나(그 일이 이 스레드를 기다릴 수 있다) 한도를 넘으면 **아무것도 하지 않고 거짓**이다.
   기다림·얻음·포기는 원자 값 하나로 정하므로, 포기한 뒤 늦게 얻어 연결이 맡긴 채 남는 일은 없다.

순서는 늘 region → 연결이다. 네트워크 스레드는 region 을 막고 기다리지 않으므로 고리가 생기지 않는다.

## 5. 되살리기

```
되살아날 자리 찾기(목적 월드 region) → 이벤트(옛 월드에 있는 채로) → 이벤트가 정한 월드·자리로 떼어 옮기기 → 패킷(Paper 순서) → 편입
```

- **네트워크 스레드에서 시작한 것**(클라이언트의 되살아나기 단추, 크레딧 끝): 지금처럼 비동기로 이어 간다. 이벤트를 옮기기 앞으로 당기고
  정해진 월드로 옮긴다.
- **전역 스레드에서 시작한 것**(예약 작업·명령·주 스레드 이벤트의 `spigot().respawn()`, `PlayerList#respawn`): 플레이어 region 을 빌리고
  연결을 넘겨받아 그 자리에서 끝낸다. 청크는 Paper 처럼 그 자리에서 올린다. 돌이킬 수 없는 일을 하기 전에 못 얻은 것이 있으면
  비동기 길로 넘긴다.
- **region 틱 안에서 부른 것**(죽음 이벤트 처리기, 엔티티 스케줄러): 비동기 길. 죽음 처리 한가운데에서 되살리면 나머지 죽음 처리가 되살아난
  플레이어에게 돈다 — Paper 에서도 알려진 문제라 플러그인들은 한 틱 뒤에 부른다.

`PlayerList#respawn(player, keepAll, removal, reason, location)` 의 갈래:

| location | keepAll | 하는 일 |
|---|---|---|
| 없음 | 거짓 | 죽음 되살리기(살아 있어도 한다): 이벤트, 효과·체력 처음으로, 정박기 소리 |
| 없음 | 참 | 크레딧 되살리기: 이벤트, 값 유지 |
| 있음 | 참·거짓 | 그 자리로 옮기기만: 이벤트 없음, 값 유지, 같은 월드여도 되살아나기 패킷 |

`reset()`·`restoreFrom()` 은 Paper 에서 되살리기의 한 조각이고 같은 객체에 부른다. `reset` 은 서버의 같은 일(효과·체력·배고픔·공기·불·추락 …
처음으로)로 잇고, `restoreFrom` 은 자기 자신에게 부르면 Paper 와 같이 값이 그대로다. 다른 플레이어의 값을 옮기는 쓰임은 잇지 않는다(7장).

## 6. 내보내기

`PlayerList#remove` 와 `removePlayerFromWorld`·`onDisconnect` 는 서버의 퇴장 처리(`leave`)를 부른 자리에서 한다. 퇴장 처리는 원래
전역 스레드에서도 네트워크 스레드에서도 돌게 만들어져 있어 연결만 넘겨받으면 된다. `remove` 는 퇴장 문구를 돌려주기만 하고,
나머지 둘은 알린다(Paper 와 같다). 두 번 불러도 한 번만 나간다.

다른 점 하나: 끝나면 접속을 닫는다. Paper 는 이 메서드만 부르면 채널을 열어 둔 채 월드에 없는 플레이어를 계속 틱한다.

비동기 스레드에서 부르면 전역 스레드에 넘기고 기다린다(2026-12-05 결정: 비동기에서 부른 동기 이벤트).

## 7. 하지 않는 것과 까닭

- **가짜 플레이어 접속시키기**(`placeNewPlayer`): 구현하며 잰 결과를 8장에 적는다.
- **다른 플레이어의 값을 옮기는 `restoreFrom`**: Paper 의 엔티티 쪽 몸통은 옛 엔티티의 Bukkit 객체를 새 엔티티에 옮긴다. Furnace 의 Bukkit
  객체는 접속 하나에 묶여 있어 옮길 수 없다. 부르면 까닭과 함께 던진다.

## 8. 결과

(구현 뒤 채운다)
