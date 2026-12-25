# kind=chunk (2026-12-20)

받는 쪽: 서버 월드에 붙은 청크 보기(`ChunkAccess`·`LevelChunk`). 호환 `Peers.chunk` 가 api 월드와 청크 첫 칸의 블록 x·z 를 낸다(그 순간 값).
`check=pos` 만, 레벨 인자는 받지 않는다. 서버는 그 청크의 주인 region 스레드로 옮겨(`PortGuards.ownedLevel`/`atPos`, y=0) `PortKinds.chunk` 로 레벨이 가진 **로드된** 청크 칼럼
(`block.ChunkLevel#listenerChunk`)을 받는다. 로드돼 있지 않거나 줄의 서버 클래스가 아니면 `PortRefused`(청크를 만들거나 올리지 않는다).

줄 예: `5-level-chunk-storage.ports` — `ChunkAccess#incrementInhabitedTime`·`setInhabitedTime`·`isUnsaved`. 시험: `PortSpecChunkTest`, `NmsChunkPortTest`.
