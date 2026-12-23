# 서버 몸통·연결 shim (2026-12-23)

## 채운 것
- `BlockableEventLoop`: 작업 대기열을 이 루프가 들고 전역 스레드가 하나씩 꺼낸다. `pollTask`·`runAllTasks`·`dropAllTasks`·`getPendingTasksCount`·`profiledMetrics` 와 그에 기대던 `MinecraftServer#pollTask`·`executeModerately`·`dumpMiscStats` 가 산다.
- `Connection#disconnect(DisconnectionDetails)`: `disconnect(Component)` 와 같은 길(내보내기).
- `PlayerList#reloadResources`: Bukkit `updateResources` 와 같은 길.
- 측정(클라우드, 전체 껍데기 jar): 던지는 메서드 1012 → 1001.

## 남긴 것과 까닭 (서버·연결 쪽 약 300개)
- 서버 주 루프·기동·종료(`runServer`·`tickServer`·`tickChildren`·`loadLevel`·`prepareLevels` 등): Furnace 는 이 루프로 돌지 않는다. 플러그인이 부르면 서버를 한 번 더 돌리는 뜻이라 옮길 수 없다.
- 로그인·설정·핸드셰이크·상태 처리기, `ServerConnectionListener`: 플러그인이 이 객체를 얻을 길이 없다(shim 이 만들지 않는다).
- `Connection` 의 클라이언트 쪽(`connectToServer`·`initiate*`), 암호화·프로토콜 전환: 서버의 진짜 연결이 이미 한 일이다.
- 채팅 서명 사슬(`ServerGamePacketListenerImpl` 의 `signedMessageDecoder`·`lastSeenMessages` 계열): 서버 연결 안쪽 상태. 묶어서 설계해야 한다.
- `PlayerList#respawn`·`placeNewPlayer`·`remove`: Paper 는 부르는 자리에서 끝나는데 Furnace 의 되살리기·접속은 연결 스레드를 거쳐 나중에 끝난다. 설계가 필요하다.
- gametest 틀, Swing 창(`MinecraftServerGui`): 서버에 없는 기능.
