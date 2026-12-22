# 플러그인이 접속 파이프라인에 단 netty 처리기 (2026-12-22)

## 문제
Paper 플러그인(TAB 등)은 `connection.channel.pipeline().addBefore("packet_handler", 이름, ChannelDuplexHandler)` 로 그 플레이어의 모든 패킷을 본다.
Furnace 는 접속마다 가상 채널(`VirtualChannel`)만 두고 서버 자신의 패킷은 거기로 흘리지 않았다. 예외는 `Connection#channel` 을 프록시로 갈아 끼우는
라이브러리(ProtocolLib 다리)뿐이라, 처리기만 단 플러그인은 자기가 보낸 패킷조차 못 봤다(보내기·받기 모두).

## 고친 길
- 처리기가 늘거나 줄면 `VirtualChannel#pipeline` 껍데기가 `Connection#compatRescanHandlers` 를 부른다. 패킷 객체를 보는 플러그인 처리기가 있으면 그 접속에만
  걸개(`PipelineTap` → `ConnectionInternals.Tap` → 서버 `PacketServiceImpl.Tap#connection`)를 건다. 없으면 드는 비용은 volatile 칸 하나 읽기다.
- 보내는 순서: 종류별 패킷 리스너 → 걸개(처리기, 있으면 ProtocolLib 까지) → 인코딩. 받는 순서: 걸개 → 리스너 → 서버.
- 처리기는 진짜 네트워크 스레드에서 패킷 순서대로 돈다(주 스레드 표시 없음). 걸개가 있는 동안 가상 채널의 이벤트 루프도 그 스레드다.
- 처리기가 넘기지 않으면 버리고, 여러 개를 쓰면 쓴 순서대로 나간다. 번들은 `ClientboundBundlePacket` 하나로 보인다.
- 손대지 않은 패킷은 원래 바이트가 그대로 나간다(되돌린 값이 같으면 같은 객체를 돌려준다).

## 함정
- `ctx.pipeline()` 은 껍데기가 아니라 원래 파이프라인이라 거기서 빼면 알림이 없다 → 걸개가 패킷 256개마다 다시 훑는다.
- 내장 채널의 `newChannelPipeline` 이 final 이라 파이프라인을 상속으로 못 바꾼다 → `java.lang.reflect.Proxy` 껍데기.
- ProtocolLib 도 자기 처리기를 단다. 다리가 켜져 있으면 그 플러그인의 클래스 로더에서 온 처리기는 세지 않는다(안 그러면 모든 종류를 풀게 된다).
- 다른 처리기와 ProtocolLib 이 함께 있으면 걸개가 라이브러리의 이벤트 루프 프록시까지 지나고, 다리의 구독(`onPacket`·`onInbound`)은 그 접속을 건너뛴다(두 번 보이지 않게).
- TAB 은 `ClientboundPlayerInfoUpdatePacket(EnumSet, List)` 생성자로 바꾼 패킷을 만든다. Paper 가 공개로 연 생성자인데 shim 은 비공개였다.
- 시험의 `TestPlayer#messageLines` 는 리스너 자리에서 모으므로 처리기가 바꾼 것이 안 보인다 → `received(종류)` 로 본다.

## 안 되는 것
- 바이트를 보는 자리(소켓과 `decoder`/`encoder` 사이)의 처리기와, 서버 채널에 끼어들어 접속 초기화를 바꾸는 플러그인(packetevents·ViaVersion 방식).
  이 채널에는 바이트가 흐르지 않는다. 그런 처리기는 부르지 않고 한 번 경고한다.
- shim 으로 못 바꾸는 종류·값은 처리기에 보이지 않고 그대로 나간다.

## 확인
- TAB 6.3.0 을 `tools/plugin-compare`(PR 1405)로 Paper 1.21.1 과 견줌: 접속, 게임모드 변경, 두 번째 플레이어 접속·퇴장에서 탭 목록 이름이 같다(고치기 전엔 꾸밈 없음).
- 처리기 없는 접속의 패킷 하나 보내기(시험 서버, 시간 패킷 2만 개씩 15번 가운뎃값, 두 번 실행): 고치기 전 1264·1210ns, 고친 뒤 1142·1250ns — 흔들림 안. 처리기가 있으면 1266·1368ns.
