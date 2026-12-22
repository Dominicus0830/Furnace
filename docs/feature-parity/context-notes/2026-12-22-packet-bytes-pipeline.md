# 접속 통로에서 바이트를 직접 다루는 플러그인 (2026-12-22)

ViaVersion·ViaBackwards·packetevents 처럼 패킷 객체가 아니라 바이트를 바꾸는 플러그인이 Paper 와 같은 자리에서 돌게 했다.
앞 단계는 `2026-12-22-netty-pipeline-handlers.md`(패킷 객체를 보는 처리기, PR 1415).

## 구조
- 플러그인이 끼어드는 길은 셋이다: Paper `ChannelInitializeListenerHolder`, 서버 채널에 처리기 달기, 서버 채널 `ServerBootstrapAcceptor#childHandler` 바꾸기.
  `ServerChannels` 가 가짜 듣기 채널로 셋을 모두 받는다. 아무도 안 끼어들었으면 접속마다 volatile 한 번 읽고 끝난다(통로에 아무것도 안 단다).
- 끼어들었으면 접속마다 가상 채널(`VirtualChannel`)을 하나 만들어 플러그인에게 주고, 진짜 통로의 `handler` 바로 앞에 `WireLink` 를 단다. 압축·암호를 푼
  패킷 본문(`[VarInt 번호][내용]`)이 가상 채널의 `decoder` 앞 / `encoder` 뒤를 지나 돌아온다. 자리 이름은 바닐라와 같다.
- 같은 가상 채널이 나중에 `ServerPlayer#connection.connection.channel` 이다. 그래서 바이트 처리기와 PR 1415 의 패킷 객체 처리기가 한 통로에 함께 있다.
- 서버 쪽 다리는 `Internals#onChannelOpen(ChannelHook)` 하나: 통로가 열릴 때, 압축이 켜질 때, 그 접속의 플레이어가 들어갈 때(첫 play 패킷 전).
  서버 접속 코드는 자기 형식 `net.ChannelHooks` 만 알고 `InternalsImpl` 이 감싼다(어댑터 경계 ③, 허용 목록 그대로).
- 미리 압축해 접속끼리 나누는 청크 조각은 플러그인이 바이트를 안 바꿨으면 그대로 나간다(`Internals#sharedFrame`).

## 함께 고친 서버 차이
- 알려진 팩 답이 서버 목록과 다르면(옛·새 버전 클라이언트) 레지스트리 내용을 모두 보내야 한다. 전에는 이름만 보내 클라이언트가 끊겼다.
  숫자 NBT 종류까지 바닐라 코덱과 같다(`RegistryNbt`). Paper 가 보낸 것과 바이트 단위로 같음을 견줘 확인했고 시험은 그 해시를 쓴다.
- 플러그인은 모두 만든 뒤에 `onLoad` 를 차례로 부른다(ViaBackwards 가 ViaVersion 의 `onLoad` 전에 자리를 잡는다).
- `CraftPlayer#addChannel`·`removeChannel`. 무적(크리에이티브) 플레이어의 남은 불 시간은 1틱까지만.

## 함정
- 1.20.2 보다 옛 클라이언트는 설정 단계가 없어 ViaVersion 이 finish_configuration 에 **그 쓰기 안에서** 바로 답한다. 서버가 쓰는 중에 들어온 받는 패킷은
  `WireLink` 가 모았다가 그 쓰기가 끝난 뒤 넘긴다.
- `ServerPlayer#connection` 은 누가 읽을 때 만들어진다. 접속이 열릴 때 단 패킷 객체 처리기는 그 전까지 아무것도 못 봤다(가끔만 나는 시험 실패로 찾음)
  → 플레이어가 들어갈 때 알려, 객체 처리기가 있으면 그때 만든다.
- 처리기가 던진 오류를 아무도 안 삼키면 바닐라처럼 접속을 끊는다(객체 처리기 쪽은 PR 1415 결정대로 원래 패킷을 보낸다).
- 막 나간 플레이어에게 보낸 패킷은 `ClosedChannelException` 으로 끝난다 — 바닐라처럼 조용히 버린다(전에는 "첫 오류: null" 경고).

## 안 되는 것
- `splitter` 보다 소켓 쪽(암호·압축이 걸린 날바이트)에 단 처리기에는 진짜 날바이트가 아니라 푼 본문이 보인다.
- 로그인·설정 단계의 패킷과 API 에 종류가 없는 패킷(play `login` 등)은 **객체**로는 안 보인다. 바이트로는 모두 보인다.
- `PacketEncoder#encode`·`PacketDecoder#decode` 를 플러그인이 직접 부르는 것은 아직 안 된다.

## 확인
- `tools/plugin-compare` 의 `viaversion-old-client` 시나리오(접속·이동·블록 놓기/부수기·창·아이템·차원 이동)를 Paper 1.21.1 과 Furnace 에서 1.18.2, 1.20.4, 1.21.4 봇으로
  견줌. 남은 차이는 때맞춤(네더 용암, 떨어지는 중의 높이)과 봇 라이브러리의 소리 이름이다. 불 표시 차이는 고쳤고 다시 견줘 없어졌다(1.20.4).
  **정정:** 처음 기록에는 네더로 간 봇에게 옛 월드의 엔티티가 남는 차이를 빠뜨렸다 — `2026-12-22-leave-level-entities.md` 에서 고쳤다.
- 1.12.2, 1.16.5, 1.18.2, 1.20.1, 1.21.1, 1.21.8 봇이 한 서버에 함께 접속했다.
- packetevents 2.15.1(혼자, ViaVersion 과 함께), ProtocolLib 5.3.0 + ViaVersion: 보기·바꾸기·버리기가 Paper 와 같다.
- 속도(네트워크 스레드 CPU, 패킷 2만 개씩 25번, 앞 10번 버린 가운뎃값): 플러그인 없이 고치기 전 1198·1257ns, 고친 뒤 1238·1259ns — 흔들림 안.
  ViaVersion 을 넣으면 1648ns(같은 시험에서 Paper 는 3096ns, ViaVersion 을 넣으면 3321ns).
- 비교에서 찾았지만 이 일과 무관한 빈칸: 플레이어가 다칠 때 곁의 다른 플레이어가 듣는 소리(`LivingEntity#playHurtSound`)를 Furnace 가 보내지 않는다.
