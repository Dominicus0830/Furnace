# 로그인 단계 플레이어의 `transferCookieConnection` (2026-12-24)

GrimAC 2.3.75 를 켜면 아무도 접속하지 못했다(`PacketEvents failed to inject into a channel`, PR 1582 뒤).

## 원인
- packetevents 는 `PlayerLoginEvent` 에서 `ServerPlayer` 의 `CraftPlayer.TransferCookieConnection` 형식 필드를 읽고, 그 안의 `Connection` 필드로 접속의 채널을 찾는다.
  못 찾으면 그 이벤트에서 접속을 거절한다.
- Paper 1.21.1 `PlayerList.canPlayerLogin` 은 이벤트를 부르기 전에 그 칸에 로그인 처리기(`ServerLoginPacketListenerImpl`)를 넣는다. `connection` 은 null 이다.
- 1582 부터 Furnace 도 이 이벤트를 로그인 단계에서 부르는데 두 칸이 모두 null 이었다. 그 전에는 게임에 들어갈 때 불러 둘 다 있었다.

## 고침
- `ServerChannels#loginListener` 가 껍데기의 Paper 로그인 처리기를 만들어 단다. 그 연결은 접속이 열릴 때 만든 것이고, 끼어든 플러그인이 없어 안 만들었으면 그때 만들어
  단다(`linkNow`). 게임에 들어간 뒤 `ServerPlayer#connection.connection` 도 같은 객체라, 로그인 이벤트에서 단 처리기가 게임 중에도 남는다.
- 플러그인이 `getHandle()` 을 부를 때만 만든다. 안 부르는 접속에는 비용이 없다.
- `PlayerList#canPlayerLogin` 을 플러그인이 직접 부르는 길도 넘긴 처리기를 단다.

## Paper 와 다른 점
설정 단계에 들어가도 월드에 들어갈 때까지 로그인 처리기가 그대로다(Paper 는 설정 처리기로 바꾼다). 채널은 같고 `getProtocol()` 이 `LOGIN` 이다.

## 확인할 때
껍데기 없는 축소 빌드에는 로그인 처리기가 틀뿐이라 null 이다 — `fullShellsTest`(`LoginStageShellTest`)와 배포와 같은 `-PrequireFullShells=true` jar 로 볼 것.
`PlayerLoginEvent` 의 때를 바꾸는 일은 ProtocolLib 만으로 확인하지 말고 packetevents 를 품은 플러그인(GrimAC)도 넣어 볼 것.
