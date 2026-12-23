# 패킷·코덱 설계 2장: PacketUtils (2026-12-23)

- "그 스레드"는 접속 처리자면 그 플레이어가 있는 청크를 가진 지역 스레드다. 넘기는 것은 플레이어의 `entityScheduler`(떠나면 버려짐).
- **서버의 `PlayerHandle` 은 `isOwnedByCurrentThread()` 를 구현하지 않아 늘 false 다**(API 기본값). `PacketUtils` 는 `ChunkInternals#ownsChunk` 로 본다. 다른 곳에서 플레이어에게 그 메서드를 믿으면 안 된다.
- Paper `handleCustomPayload` 는 브랜드를 적은 **다음에** 스레드를 넘긴다. 지역 밖 스레드에서 부르면 브랜드 적기가 주인 지역을 기다린다.
- 처리 수는 `ConnectionHandler.handlePlay` 의 `LongAdder` + 여기를 거쳐 넘긴 수다.
- `BlockableEventLoop#executeIfPossible` 은 연결 줄(`links`)이 이미 채운다. 손으로 더하면 `checkLinks` 가 "line not used" 로 막는다.

- 글 코덱(4장): `TranslatableContents` 의 조각 캐시만 했다. `createCodec`·`hasAnyTranslations` 는 월드·청크 스레드의 `Style`·`PaperAdventure` PR(1509·1516)과 같은 파일이라 병합된 뒤 다시 잰다.
