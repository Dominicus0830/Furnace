# 접속한 플레이어를 설정 단계로 되돌리기 (2026-12-23)

설계: `docs/compat/connection-handler-state-2026-12-23.md` ⑥. NMS `switchToConfig`·`shouldHandleMessage`·`ServerConfigurationPacketListenerImpl#returnToWorld`.

## 흐름
1. `switchToConfig` 는 region 을 빌려 플레이어를 월드에서 내보낸다(`PlayerQuitEvent` 는 나가고 접속 끊김 로그·`PlayerConnectionCloseEvent` 는 안 나간다).
2. 접속 루프에서 `ReconfigurationGate`(파이프라인 꼬리)를 걸어 옛 `Player` 의 늦은 쓰기를 버리고 `start_configuration` 을 보낸다. 확인 패킷이 올 때까지 다른 play 패킷은 읽고 버린다.
3. 확인이 오면 `ConnectionHandler` 를 새 것으로 바꿔 끼운다. 설정 단계에 잡아 두는 동안은 keep-alive 만 보내고 설정 제한 시간은 걸지 않는다.
4. `returnToWorld` 가 설정 끝 패킷을 보내면 보통 접속처럼 다시 들어온다(`PlayerJoinEvent`).

## 함정
- 옛 `Player` 객체는 채널에 직접 쓴다. 게이트 없이 상태만 바꾸면 늦게 온 play 패킷이 설정 단계 접속자에게 가서 끊긴다.
- 플러그인이 netty 처리기를 건 서버에서는 호환 `Connection` 의 태이프를 떼고 다시 걸어야 한다. 안 그러면 다시 들어온 뒤의 패킷이 플러그인 처리기를 지나지 않는다(봇 시험에서 쓰기 수가 멈춰 찾음).

## 남은 차이
- `/debugconfig unconfig` 를 NMS 몸통 그대로 돌리면 `getConnections()` 가 잡아 둔 접속을 담지 않아 "Can't find player to unconfig" 가 나온다. 플러그인은 받은 처리기의 `returnToWorld` 를 부르면 된다.
- `returnToWorld` 는 밴·화이트리스트를 다시 보지 않는다.

## 확인
오프라인 서버 + mineflayer 봇 + 시험 플러그인: 왕복 3번(설정 단계에 35초 머문 것 포함), 잡아 둔 상태에서 끊기, 다시 접속. netty 처리기를 건 경우와 안 건 경우 모두 오류 없음, 다이아몬드·청크 유지. Paper 와 나란히 견준 것은 아니다.
