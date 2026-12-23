# 패킷·코덱 설계 5장: 청크 바이트 (2026-12-23)

- `ChunkPacketInfo` 는 값 클래스라 호환 모듈의 진짜 클래스로 뒀다. 자리표(비트 수·팔레트·자료 배열 시작 자리)는 `PalettedContainer.Data#write` 가 채운다.
- 설계가 걱정한 "팔레트를 다시 고르면 바이트가 달라진다"는 평지 + 섞은 블록 구역에서는 나타나지 않았다: shim 섹션 쓰기의 바이트가 서버 `ChunkSerializer` 와 같다(`ChunkPacketDataTest`). 칸을 여러 번 바꿔 서버 팔레트에 옛 항목이 남은 구역은 견주지 않았다(가정).
- 본문 생성자는 크기를 먼저 재지 않고 늘어나는 버퍼에 쓴다(다른 스레드에서 읽는 사이 청크가 바뀌어도 길이가 어긋나지 않게).
- Furnace 가 스스로 보내는 청크 패킷은 이 길을 타지 않는다. 플러그인이 NMS `ClientboundLevelChunkWithLightPacket(chunk, …)` 를 만들어 보내면 여전히 서버가 그 청크를 다시 보낸다.
