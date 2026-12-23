# ProtocolLib 에 접속·로그인·설정 단계 패킷 보이기 (2026-12-23)

ProtocolLib 5.4.0 을 Paper 1.21.1 과 Furnace 에 나란히 넣고, 모든 종류를 듣는 리스너로 같은 봇 행동을 재서 만든 목록과 고친 방법이다.

## 안 보이던 것 (고치기 전)
- 게임에 들어가기 전 전부: 핸드셰이크 1종, 상태 조회 4종, 로그인 4종, 설정 9종.
- 게임 중 서버가 값으로 풀 다리가 없던 18종(login·respawn·boss_event·commands·explode·level_particles·open_screen·recipe·update_recipes·
  update_advancements·set_objective·set_player_team·block_entity_data 등)과 클라이언트가 보내는 플러그인 메시지, 그리고 번들.

지금은 Paper 에서 보이던 종류가 모두 보이고, 순서와 주 스레드 여부도 같다.

## 어떻게 보이나
- **게임에 들어가기 전**: 서버는 이 단계의 패킷을 값으로 주고받지 않는다. 플러그인이 새 접속에 끼어들었을 때만 있는 접속 통로(`WireLink`)에서
  `WirePackets` 가 본문을 바닐라 코덱으로 풀어 파이프라인을 지나게 하고, 남은 것을 다시 본문으로 바꾼다. 손대지 않은 패킷은 **받은 바이트 그대로** 나간다.
- **게임 중 18종**: `PacketBytes` 가 Furnace 패킷 → 본문 → NMS `STREAM_CODEC` 으로 돌린다. 전체 껍데기가 있어야 한다.
- **번들**: 라이브러리가 번들을 듣는 동안만 접속 걸개(`PipelineTap`)를 켠다. 안 들으면 걸개가 없다.
- 라이브러리가 듣는 종류만 푼다(핸드셰이크·로그인 시작은 늘 — ProtocolLib 이 접속자의 버전과 이름을 거기서 익힌다). 끼어든 플러그인이 없는 서버의
  접속은 통로 자체가 없어 달라지는 것이 없다.

## 접속 방어
로그인 전 단계는 아무나 닿는다. 그래서
- 받는 속도 제한(`ConnectionHandler#admit`)을 **리스너보다 먼저** 센다. 본문 크기·압축 한도는 예전 자리(통로 앞)에서 그대로 막는다.
- 풀 수 없거나 뒤에 바이트가 남는 패킷은 리스너에 보이지 않고 서버에도 닿지 않으며 접속이 끊긴다. 리스너를 피해 서버에 닿는 길을 남기지 않는다.
- 리스너가 던지면 원래 패킷으로 이어 간다(게임 중과 같은 규칙).

## 함정
- ProtocolLib 은 접속 받는 채널의 `eventLoop().execute(…)` 로 처리기를 단다. `EmbeddedChannel` 의 이벤트 루프는 누가 돌려 주지 않으면 일을 쌓아만
  두므로 새 접속에 한 번도 끼어들지 못했다(그래서 이 단계가 통째로 안 보였다). `ServerChannels` 의 채널은 올린 자리에서 바로 돈다.
- 플러그인 메시지 패킷은 안에 버퍼를 담아 한 번 쓰면 비워진다. 비교 기준은 보여 줄 패킷이 아니라 따로 읽은 것으로 만든다.
- 전체 껍데기의 필드가 이름 순서였다(1,203개 클래스). ProtocolLib 은 "Optional 필드의 둘째"처럼 순서로 고르므로 서버 목록 응답을 바꾸려 하면
  `ClassCastException` 이 났다. 생성 끝에서 `FieldOrder` 가 Paper 선언 순서로 다시 늘어놓는다.
- 서버가 보내는 플러그인 메시지는 설정 단계와 게임 중의 코덱이 다르다(`CONFIG_STREAM_CODEC` — 서버 이름표가 `BrandPayload`).
- 압축 알림(SET_COMPRESSION)을 리스너가 버리면 압축을 켜지 않는다. 바닐라도 그 패킷이 나간 뒤에 켠다.

## 남은 차이
- 로그인·설정 단계의 `PacketEvent#getPlayer()` 는 임시 플레이어다(`isPlayerTemporary() == true`, 주소는 맞고 이름은 `UNKNOWN[주소]`).
  Paper 1.21.1 은 로그인 중에 플레이어 객체를 만들어 `PlayerLoginEvent` 를 부르지만 Furnace 는 설정이 끝난 뒤에 만든다. 이름은 로그인 시작 패킷에서 읽을 수 있다.
- 전체 껍데기가 없는 서버(껍데기 만들기를 끈 경우)에서는 예전처럼 게임 중의 일부 종류만 보인다.

## 시험
`LoginStageShellTest`(단계마다 보기·바꾸기·버리기·나중에 넣기·끊기, 잘못된 패킷, 도배, 손대지 않은 바이트), `PacketCodecShellTest`(18종),
`ProtocolLibBridgeTest#bundlesAreSeenWholeWhileTheyAreListenedTo`, `FieldOrderTest`. 실제 ProtocolLib 5.4.0 과 ViaVersion 5.13.2 를 함께 켠 접속도 확인했다.
