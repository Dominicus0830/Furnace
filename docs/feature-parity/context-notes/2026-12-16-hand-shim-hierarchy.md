# 손 shim 상위 사슬을 Paper 와 맞추기 (2026-12-16)

몸통 복사 생성기(BodyCopies)는 상위 사슬이 Paper 와 다른 손 shim 을 클래스째 건너뛴다(복사한 몸통의 프레임·생성자 호출이 Paper 사슬을 가정해 검증기가 거부).
`hierarchyDiffers` 로 걸리는 손 shim 가운데 서버 쪽 실상태 없이도 사슬을 맞출 수 있는 것을 맞췄다.

| 클래스 | 전(손 shim 상위) | 후(Paper 와 같음) | 메모 |
|---|---|---|---|
| RandomSequences · MapItemSavedData | Object | SavedData(새 손 shim) | SavedData 는 비공개 `dirty` 필드만. RandomSequences 는 Paper 와 같은 비공개 필드 넷(salt·includeWorldSeed·includeSequenceId·sequences)과 초기값 |
| Connection | ChannelInboundHandlerAdapter | SimpleChannelInboundHandler<Packet<?>> | `channelRead0` → `read`. 기존 `channelRead` 덮어쓰기는 그대로 |
| PacketDecoder | ChannelInboundHandlerAdapter | ByteToMessageDecoder | 가상 채널은 패킷 객체만 흘려 상위 `channelRead` 가 그대로 넘긴다. `decode` 는 UnsupportedNmsCall |
| PacketEncoder | ChannelOutboundHandlerAdapter | MessageToByteEncoder<Packet<T>> | 상위 `write` 는 Packet 을 바이트로 바꾸므로 `write` 를 덮어 객체 그대로 넘긴다. `encode` 는 UnsupportedNmsCall |
| ImposterProtoChunk | ChunkAccess | ProtoChunk(새 손 shim) → ChunkAccess | ProtoChunk 의 블록·유체 읽기는 Paper 바이트코드 그대로(높이 밖 VOID_AIR) |

## 일부러 안 맞춘 것
- **PoiManager**(Paper 상위 SectionStorage): 서버가 POI 를 청크마다 들고 있고 shim 은 그 보기(add·remove 만)다. SectionStorage 를 이으면 Paper 몸통이 `storage` 같은 필드를 읽는데 보기에는 그 상태가 없다 — 복사해도 가짜 상태에서 도는 몸통이 된다.
- **PathPackResources**(Paper 상위 AbstractPackResources): Furnace 에 팩 저장소가 없어 공급자만 있고 열면 UnsupportedNmsCall. 상위를 맞추려면 팩 읽기 전체를 새로 만들어야 한다(별도 일감).
- MapItemSavedData 는 상위만 맞췄다. 표시·깃발·추적 목록(`decorations`·`bannerMarkers`·`carriedBy…`) 필드를 빈 맵으로 두면 그 메서드가 서버에 아무 영향 없는 채 "성공"하므로 필드를 더하지 않았다.

## 함정
- 생성(spec) 클래스로 SavedData 를 만들면 그 하위 껍데기(Raids·MapIndex·CommandStorage$Container …)가 "채운 상위 생성자" 규칙(Fills)에서 탈락해 채움 기준선이 4개 줄어든다. 손 shim(src/main/java)으로 두면 합치기가 Paper 몸통을 붙여 기준선을 지킨다.
- `ref` 틀 클래스는 `ShimCtor` 생성자뿐이라 손 shim 이 상속할 수 없다(설계서 "생성자를 덧씌울 필요는 이번 범위에 없다").
- NmsLinkerTest 의 "없는 NMS 클래스" 예는 손 shim 이 되면 깨진다 — 아직 없는 클래스(지금 UpgradeData)로 바꿀 것.
- 숫자(`ShimMethodCount`, 기준 461f54136): 던짐 9,105 → 9,000(−105), 동작 45,797 → 45,924(+127), 분모 54,902 → 54,924.
