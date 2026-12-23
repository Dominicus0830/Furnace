# 연결 처리기 상태 — 끊김·이동·설정 단계·요청 제한 설계 (2026-12-23)

대상: 분류표(2026-12-23)의 묶음 B(끊김 상태)·C(접속 처리기 상태)와 `PlayerList#tick`. 23개 가운데 `onDisconnect` 둘과 `removePlayerFromWorld` 둘은
`player-lifecycle-chat-signing-2026-12-23.md` 에서 이미 했다. 남은 것은 **19개**다.

원칙은 앞 설계와 같다. 값의 주인은 서버 연결이고 shim 은 그 값을 비춘다. 연결 상태는 그 연결의 네트워크 스레드(`ConnectionHandler.onLoop`)에서만 바꾼다.
플러그인 이벤트는 그 플레이어의 지역 스레드에서 부른다.

## 1. 순서

| 순서 | 부품 | 풀리는 메서드 | 서버를 고치나 |
|---|---|---|---|
| ① | 닫는 중 상태 | `close` `checkIfClosed` `keepConnectionAlive` | 예(작음) |
| ② | 사용 요청 제한 | `checkLimit` | 예 — **지금 서버에 없는 동작** |
| ③ | 이동·표지판·추천 | `fireFailMove` `updateAwaitingTeleport` `updateSignText` `sendServerSuggestions` | 값 꺼내기만 |
| ④ | 연결의 끊김 기록 | `disconnect0` `Connection#getDisconnectionDetails` `Connection#handleDisconnection` | 값 꺼내기만 |
| ⑤ | 떨어진 처리기 | 생성자 둘(`ServerCommonPacketListenerImpl`, `ServerGamePacketListenerImpl`) | 아니오 |
| ⑥ | 설정 단계로 되돌리기 | `switchToConfig` `shouldHandleMessage` `DebugConfigCommand` 셋 | 예(큼) — PR 따로 |
| ⑦ | 접속자 목록 틱 | `PlayerList#tick` | 아니오 |

①~⑤와 ⑦은 한 PR, ⑥은 따로 낸다. ⑥은 접속 상태 기계를 건드리므로 되돌리기 쉬워야 한다.

## 2. ① 닫는 중 상태

Paper 의 규칙(바이트코드로 확인):
- `close()`: 아직 안 닫는 중이면 `closedListenerTime = 지금`, `closed = true`. 두 번째 부름은 아무것도 안 한다.
- `checkIfClosed(now)`: 닫는 중이 아니면 참. 닫는 중이면 늘 거짓이고, `now - closedListenerTime >= 15000` 이면 먼저 시간 초과로 끊는다(`TIMEOUT` 까닭).
- `keepConnectionAlive()`: 15초가 지났을 때, 답을 기다리는 중이면 한도(기본 30초)를 볼 뿐이고 `checkIfClosed` 는 보지 않는다. 기다리는 중이 아니면
  `checkIfClosed(now)` 가 참일 때만 새 것을 보낸다.

설계:
- 서버 `KeepAliveState` 에 `volatile boolean closed`, `volatile long closedTime` 과 `close(long now)` 를 더한다. `close` 는 값을 적고 `changed()` 를 부른다.
- `checkKeepAlive` 의 `else` 가지(새 것을 보내는 곳)를 고친다. `closed` 면 보내지 않는다. `now - closedTime >= 15000` 이면 이미 있는 시간 초과 끊기 길을 탄다.
- `delayToNextCheck` 도 고친다. `closed` 이고 기다리는 중이 아니면 `max(INTERVAL - elapsed, 15000 - (now - closedTime))` 이다. 안 고치면 0 을 돌려
  **쉬지 않고 다시 도는 고리**가 된다. 시험에 꼭 넣는다.
- shim 필드 `closed`·`closedListenerTime` 은 이미 이어진 `keepAliveTime`·`keepAlivePending` 과 같은 길로 잇는다. 메서드 셋은 그러면 Paper 몸통이 풀린다.
- `keepConnectionAlive` 는 보호 메서드이고 서버가 스스로 돈다. 플러그인이 불러도 같은 시계·같은 값이라 한 번 더 판정할 뿐이다.
- `suspendFlushingOnServerThread` 는 `volatile boolean` 자리만 둔다. 서버는 읽지 않는다. 쓰기 묶기는 서버가 따로 하며 보내는 내용과 순서는 같다.

## 3. ② 사용 요청 제한 — 서버의 실제 차이

**서버 쪽은 따로 낸 PR 에서 먼저 고친다**(`UseLimiter`, 설정 `limits.use-window-ms`). 여기 남는 일은 shim 의 `checkLimit`·`lastLimitedPacket`·`limitedPackets` 와
`GlobalConfiguration.spamLimiter.incomingPacketThreshold` 를 그 값에 잇는 것이다.

Paper 는 `use_item`·`use_item_on` 두 요청에서 `checkLimit(패킷을 받은 시각)` 이 거짓이면 그 요청을 버린다. 정한 시간(`spam-limiter.incoming-packet-threshold`,
기본 300밀리초) 안에 온 요청이 8개를 넘으면 거짓이다. Furnace 에는 이 검사가 없다. 플러그인과 상관없이 결과가 다르므로 **서버에 넣는다.**

규칙(바이트코드 그대로, 연결마다 상태 둘 `lastLimited = -1`, `limited = 0`):

```
if (lastLimited != -1 && t - lastLimited < threshold && limited++ >= 8) return false;
if (lastLimited == -1 || t - lastLimited >= threshold) { lastLimited = t; limited = 0; return true; }
return true;
```

- `limited++` 는 앞의 두 조건이 참일 때만 는다. 순서를 바꾸면 결과가 달라진다.
- 자리: `ConnectionHandler` 의 두 패킷 처리 맨 앞, 네트워크 스레드. 상태는 그 스레드만 만지므로 잠금이 필요 없다. shim 이 읽을 수 있게 `volatile` 로 둔다.
- Paper 의 순서(바이트코드로 확인): 스레드 넘기기 → `isImmobile()` 이면 버림 → `checkLimit` 이 거짓이면 버림 → 블록 되돌리기 확인(`ackBlockChangesUpTo`) → 나머지.
  **버린 요청은 확인도 하지 않는다.** 확인을 보내면 클라이언트가 미리 놓은 블록이 Paper 와 다르게 정리된다.
- 문턱값은 서버 설정에 `packet-limiter` 와 나란히 넣는다. 호환 계층의 `GlobalConfiguration.spamLimiter.incomingPacketThreshold` 는 그 값을 비춘다.
  0 이하면 검사하지 않는 것과 같다(위 식이 저절로 그렇게 된다).
- 비용은 요청 하나에 뺄셈과 비교 한 번이다.

## 4. ③ 이동·표지판·추천

- `fireFailMove`: 필드 `lastPosX/Y/Z`·`lastYaw/Pitch` 가 필요하다. Paper 에서 이 값은 "마지막으로 `PlayerMoveEvent` 를 견준 자리"다. 서버의 이동 이벤트도 같은
  기준 자리를 들고 있으니 그 값을 준다. **`lastGoodX/Y/Z` 와 섞지 않는다.** 이벤트는 부른 스레드에서 그대로 나가며, 지역 스레드가 아니면 이벤트 다리가 넘긴다.
- `updateAwaitingTeleport`: `awaitingPositionFromClient` 는 `correctionTpId != -1 || pendingTeleportId != -1` 일 때만 값이 있다. 값은 마지막으로 보낸
  순간이동 자리다. 서버에 그 자리를 담는 불변 기록 `AwaitingTeleport(id, x, y, z)` 하나를 `volatile` 로 둔다. 번호와 자리를 따로 두면 다른 스레드가 짝이 안 맞는
  값을 읽는다. `allowedPlayerTicks`·`awaitingTeleportTime` 은 이미 서버에 같은 뜻의 값이 있는지 먼저 찾고, 없으면 자리만 둔다.
  Paper 는 기다리는 중이 20틱을 넘으면 다시 보낸다. 서버가 같은 일을 하는지 구현할 때 확인하고, 안 하면 따로 적는다.
- `updateSignText`: 막는 것은 `SignBlockEntity#updateSignText(Player, boolean, List)` 하나다. 서버에 같은 메서드가 있다(`ConnectionHandler` 의 표지판 처리가 부른다).
  손 shim 이 그 칸의 지역 스레드로 넘겨 부른다. 이미 그 스레드면 바로 부른다.
- `sendServerSuggestions`: 막는 것은 `SpigotConfig` 의 값이 아니라 추천을 돌려주는 안쪽 함수다. 손으로 쓴다. 읽기 → 예외 가운데 깊이 초과가 있으면 `SPAM` 까닭으로 끊기 →
  추천 → `AsyncPlayerSendSuggestionsEvent` → 1000개까지 잘라 보내기. 자르는 수와 이벤트 순서는 서버의 추천 처리와 견준다.

## 5. ④ 연결의 끊김 기록

- `Connection.disconnectionDetails` 는 서버의 `quitReason`·`kickReason` 에서 만든다. 끊기기 전에는 null 이다. 한 번 만들면 같은 객체를 준다.
- `disconnectionHandled` 는 앞 설계에서 넣은 `left` 표시를 비춘다. `disconnectListener` 는 떨어진 연결에서만 값이 있고 서버 연결에서는 null 이다.
- `handleDisconnection()`: 서버 연결에서는 서버가 이미 한 번만 처리한다. 채널이 닫혔고 `left` 가 거짓이면 `leaveForPlugin` 으로 보내고, 아니면 아무것도 안 한다.
  Paper 몸통 그대로 돌리면 퇴장이 두 번 일어날 수 있으므로 **손으로 쓴다.** 떨어진 연결에서는 Paper 의 순서대로 처리기의 `onDisconnect` 를 부른다.
- `ServerPlayer.quitReason` 은 서버 플레이어의 끊긴 까닭을 읽고 쓴다. 쓴 값은 다음 `PlayerQuitEvent` 의 까닭이 된다.
- `disconnect0`: 서버 연결이면 이미 있는 `Connection#disconnect` 길로 보낸다. Paper 는 여기서 `PlayerKickEvent` 를 부르지 않으므로(부르는 쪽이 이미 불렀다)
  **이벤트 없는 끊기**여야 한다.

## 6. ⑤ 떨어진 처리기 — 가짜 플레이어 플러그인이 실제로 쓰는 것

가짜 플레이어를 만드는 플러그인은 `ServerGamePacketListenerImpl` 을 상속해 빈 연결로 만든다. 지금은 생성자에서 던진다.

- 생성자는 서버를 건드리지 않는다. 값은 모두 그 객체의 필드로 둔다. 같은 이름의 필드가 서버로 이어져 있으므로 **객체마다 표시 `furnaceOwn` 을 두고** 접근자가 갈라진다:
  참이면 객체 자신, 거짓이면 서버 연결.
- `player.connection = this` 를 한다. 단 **월드 밖 플레이어(`furnaceDetached()`)일 때만**이다. 접속한 플레이어에게 새 처리기를 붙이면 서버 연결과 어긋나므로
  `UnsupportedOperationException` 을 던지고 문구에 까닭을 적는다.
- 생성자의 순서는 Paper 와 같다: 공통 생성자 → `chunkSender` → `lastSeenMessages`·`messageChain` → `player.connection` → `player.getTextFilter().join()` → 채팅 사슬.
  서명 사슬 필드는 앞 설계의 `NmsChatSigning` 이 연결에서 만들므로, 떨어진 처리기에는 새 `MessageSignatureCache` 와 `Unsigned` 해독기를 준다.
- `send(Packet)` 은 연결이 떨어진 것이면 채널에 쓴다. 채널이 없으면 버린다(Paper 도 연결되지 않으면 줄에 쌓을 뿐 보내지 않는다).
- `tick()` 은 부르면 돌아야 한다. 하위 클래스가 상위를 부르는 일이 흔하다. 떨어진 처리기에서는 `keepConnectionAlive` 만 하고 이동 검증은 하지 않는다.
- 시험: 상속 클래스를 만들고, 월드 밖 플레이어에 붙이고, `send`·`tick`·`disconnect` 를 부르는 probe. 접속한 플레이어의 서버 연결이 그대로인지도 본다.

## 7. ⑥ 설정 단계로 되돌리기

Paper `switchToConfig()`: ① `waitingForSwitchToConfig = true` ② `removePlayerFromWorld()` ③ `StartConfiguration` 보냄 ④ 나가는 프로토콜을 설정 단계로 바꿈.
그 뒤 `shouldHandleMessage` 는 `ServerboundConfigurationAcknowledged` 만 받는다. 확인이 오면 새 설정 처리기를 붙인다(`DebugConfigCommand` 는 접속만 유지하고,
`unconfig` 가 다시 월드로 넣는다).

서버 설계:
1. `ConnectionHandler.switchToConfig()` 는 `onLoop` 에서 `awaitingConfigAck = true` 로 두고 `leaveForPlugin(닫지 않음)` 을 부른다. 앞 설계의 퇴장 길을 그대로 쓰므로 저장과
   `PlayerQuitEvent` 는 한 번만 난다.
2. 퇴장이 끝난 다음에만 `StartConfiguration` 을 보낸다. 먼저 보내면 퇴장 중에 나가는 플레이 패킷이 설정 단계로 새어 클라이언트가 끊긴다.
3. `awaitingConfigAck` 동안은 `configuration_acknowledged` 외의 패킷을 버린다. 프레임은 읽어서 풀어 준다(누수 방지).
4. 확인이 오면 **같은 핸들러를 되감지 않고 새 `ConnectionHandler` 로 바꾼다.** 이 클래스에는 접속 한 번을 가정한 필드가 많아 되감기는 빠뜨리기 쉽다. 새 것에는 로그인 신원,
   클라이언트 정보, 주소, 압축·암호화 뒤의 파이프라인만 넘긴다. netty `pipeline().replace` 는 네트워크 스레드 안에서 하므로 그 사이 프레임이 끼지 않는다.
5. `PlayerConnection` 객체는 새 핸들러로 옮겨 달아 플러그인이 든 참조가 계속 산다.
6. `returnToWorld()` 는 `FinishConfiguration` 을 보내고 여느 접속 길로 들어간다. 접속 이벤트(`PlayerJoinEvent`)가 다시 난다. Paper 도 그렇다.

안전 규칙: 확인이 안 오는 동안에도 keep-alive 는 돈다. `closed` 와 같은 15초 규칙이 없으니 한도(30초)로 끊긴다. 설정 단계의 keep-alive 번호는 플레이 단계와 다르므로
`send` 가 상태를 보고 고르는지 확인한다.

시험: 봇(mineflayer)으로 플레이 → 설정 → 플레이를 세 번 되풀이하고, 저장 파일, 접속 이벤트 수, 접속자 수, 남은 지역 엔티티를 본다. 확인 전에 끊는 경우와 확인 전에 채팅을
보내는 경우도 넣는다.

`DebugConfigCommand` 셋은 위가 되면 풀린다. `unconfig` 는 UUID 로 설정 단계 연결을 찾으므로 서버에 "설정 단계로 되돌린 연결" 목록(UUID → 핸들러, 동시 맵)을 둔다.
끊기면 뺀다.

## 8. ⑦ `PlayerList#tick`

Paper: `sendAllPlayerInfoIn` 을 1 늘리고 600 을 넘으면 모두에게 지연 시간 갱신을 보내고 0 으로 돌린다. 서버도 같은 주기로 보낸다. 서버가 세는 값을
`sendAllPlayerInfoIn` 으로 비추면 Paper 몸통이 풀린다. 플러그인이 `tick()` 을 부르면 Paper 처럼 한 칸 빨리 간다. 값은 전역 스레드의 것이므로 그 스레드에서만 늘린다
(다른 스레드에서 부르면 넘긴다).

## 9. 하지 않는 것

- 이동 검증 전체를 shim 의 `handleMovePlayer` 로 다시 돌리는 것. 서버 검증이 정답이고, 같은 요청을 두 번 검증하면 위치가 두 번 보정된다.
- 떨어진 처리기를 접속한 플레이어에게 붙이는 것(6장).
