# GrimAC: 접속하자마자 끊김과 끌 때 오류 (2026-12-22)

## 접속 끊김 (IndexOutOfBoundsException)
packetevents 는 취소한 패킷의 `ByteBuf` 를 **비운 채 다음 처리기로 흘린다**. 바닐라의 `decoder`(`ByteToMessageDecoder`)는 읽을 것이 없으면 부르지 않지만,
`WireLink.toServer` 는 빈 본문을 서버에 넘겼고 서버가 패킷 번호를 읽다 접속을 끊었다. 받기·보내기 모두 빈 본문을 버린다.
GrimAC 2.3.74 는 들어올 때부터 패킷을 취소해 누구도 접속하지 못했다. 바이트 처리기를 시험할 때는 "비우기" 도 넣을 것(PR 1435 의 비교 각본에는 없었다).

## 끌 때 `Failed to find removeCommand method`
Paper 는 Brigadier `CommandNode` 에 `removeCommand(String)` 를 더했고 cloud(명령 라이브러리, 많은 플러그인이 품는다)가 reflection 으로 쓴다.
Mojang 원본 1.3.10 에는 없어, 서버 라이브러리 로더(`SharedLibraryLoader`)가 그 클래스를 정의할 때 `BrigadierPatch` 로 넣는다.
루트 거울(`BrigadierCommands.MirrorRoot`)은 그 메서드를 덮어 서버 루트에서 내린다.

## 확인
- 봇(1.21.1)으로 접속·이동·`/grim help`·`/grim profile`·`stop`: 끊김·오류 없음. 전체 껍데기가 든 배포 jar(4370587ec)에 고친 클래스를 바꿔 넣어 확인.
- 껍데기 없는 로컬 빌드에서는 `SynchedEntityData#markDirty` 가 없어 GrimAC 가 따로 실패한다 — GrimAC 확인은 전체 껍데기 빌드로.
- 전에 기록한 `ServerConnectionListener` 채널 목록 오류는 이번 기준에서 재현되지 않았다.
