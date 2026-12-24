# Geyser·Floodgate 베드락 접속 (12-24)

시험 대상: Geyser-Spigot 2.12.2-b1352, Floodgate 2.2.5-SNAPSHOT b143, Paper 1.21.1-133 비교.

## 1.21.1-ember.1 에서 안 되던 까닭 둘
1. Geyser 직접 연결(기본값)은 메모리 채널에 서버의 자식 초기화기를 리플렉션으로 부른다. `ServerChannels.Child` 는 가상 채널만 받아 ClassCastException. → 가상 채널이 아니면 `Internals.acceptChannel` 로 서버가 그 채널을 받는다(바닐라 이름 표지 처리기도 붙인다). 받는 곳 등록은 `NetworkServer` 생성자에서 한다(Geyser 는 `start()` 전에 켤 때 접속한다).
2. Floodgate 는 로그인 `hello` 를 가로채 `Connection` 의 `ServerLoginPacketListenerImpl` 로 검증을 다시 시작한다. Furnace 는 리스너가 null 이라 접속이 멈췄다. → 손 shim `ServerLoginPacketListenerImpl` 을 두고 `startClientVerification` 이 서버의 `verifyAs` 로 넘긴다.

## 확인한 것(오프라인·시험 설정)
- 베드락 봇(bedrock-protocol 3.62, 1.26.70): 접속·청크 146개·채팅·걷기·블록 부수고 놓기·인벤토리가 Paper 와 같다. 직접 연결과 `use-direct-connection: false` 둘 다.
- 자바 클라이언트(mineflayer) 1.21.1·1.20.4·1.21.11·26.1: ViaVersion·ViaBackwards 5.13.2 로 접속·채팅.
- Geyser 설정: `transport: both`, `validate-bedrock-login: false`, `auth-type: floodgate`.

## 확인하지 못한 것
- Xbox 온라인 인증, 실제 베드락 게임 클라이언트 화면, NetherNet(WebRTC) 전송.

## 남은 것
- Geyser 압축 끄개가 `ClientboundLoginFinishedPacket`·`PacketLoginOutSuccess` 를 못 찾아 콘솔에 예외를 한 번 찍는다. 압축이 켜진 채 동작할 뿐 접속에는 영향 없다(Paper 콘솔에는 안 보였다, 까닭 미확인).
- 접속할 때마다 `ConnectionHandler` 가 y 에 0.05 를 더한다(저장 위치가 있어도). 진짜 클라이언트는 중력으로 내려오지만, 플러그인이 접속 직후 위치를 읽으면 Paper 보다 0.05 높다.
