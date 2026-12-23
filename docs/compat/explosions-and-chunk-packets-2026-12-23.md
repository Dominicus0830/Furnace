# 폭발·청크 패킷·바이옴 스폰·평지 설정 (2026-12-23)

플러그인이 NMS 로 직접 만드는 것들이다. 몸통은 Paper 것을 그대로 쓰고, 그 몸통이 읽는 값만 이었다.

| 플러그인이 하는 일 | 되는 것 | 알아 둘 점 |
|---|---|---|
| `new Explosion(…)` 뒤 `explode`·`finalizeExplosion` | 부술 칸 고르기, 엔티티 피해·밀기, 블록 부수기·불 | 그 자리의 주인 region 스레드에서 부른다. 이벤트도 Paper 처럼 불린다 |
| `ClientboundLevelChunkPacketData(LevelChunk)` | 서버 청크의 지금 내용으로 패킷 자료를 만든다 | 구역마다 그 순간의 내용을 새 컨테이너로 떠서 쓴다 |
| `LevelChunkSection.write`·`PalettedContainer.write` 의 셋 받는 꼴 | 패킷의 배치(비트 수·팔레트·자리)를 `ChunkPacketInfo` 에 적는다 | 서버가 보내는 패킷은 이 길을 쓰지 않는다 |
| `Biome.getMobSettings()` 의 `getMobs`·`getMobSpawnCost` | 서버 바이옴 데이터의 스폰 목록과 비용 | 목록 순서는 데이터에 적힌 순서다(무작위 고르기가 순서를 따른다) |
| 바닐라 `MobSpawnSettings.Builder` 로 만든 스폰으로 바이옴 등록 | 서버 바이옴 정의로 옮긴다 | 전에는 예외였다 |
| `FlatLevelSource.settings()` | 평지 월드의 층·바이옴·지형지물·호수·구조물 묶음 | 처음 물을 때 만든다. 고쳐도 서버의 생성은 안 바뀐다 |

상태의 충돌 모양 질문(`moonrise$getConstantCollisionShape` 와 그 짝)은 상태만 보고 답할 수 있을 때만 모양을 준다. 액체와 자리에 따라 모양이 바뀌는 블록은 null 이다.
바닐라의 모든 상태에 물어 견줬다: 캐시 있는 26,505개 가운데 null 은 물·용암 32개뿐이고, 나머지는 캐시 모양과 같다.
