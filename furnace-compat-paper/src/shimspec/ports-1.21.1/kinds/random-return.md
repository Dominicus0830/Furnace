# 반환 kind=RandomSource — 서버 옛 LCG 난수를 shim 난수로

2026-12-05, 영역 5·6 스레드.

- 서버 메서드는 새로 만든 **바닐라 옛 LCG 난수**(`block.LegacyRandomSource`, `RandomSource.create(seed)`)를 돌려준다. 다리는 그 **48비트 내부 상태(long)** 로 넘기고(`PortKinds.randomOut`), 호환 쪽 `Peers.legacyRandom` 이 같은 상태의 shim `LegacyRandomSource` 를 만든다 — 그래서 돌려받은 난수는 `setSeed`·`fork`·`nextGaussian` 까지 바닐라 shim 그대로다.
- 거절(정직하게 PortRefused): 가우스 값이 대기 중인 난수, 옛 LCG 가 아닌 난수(Xoroshiro 등). 더 필요하면 상태 형식(종류+상태 배열)을 늘린다.
- 모든 검사·받는 쪽에서 반환으로만 쓴다(인자 RANDOM 은 따로: 플러그인 난수를 콜백으로).
- 줄 예: `class net.minecraft.world.level.levelgen.WorldgenRandom = block.LegacyRandomSource kind=value` / `static seedSlimeChunk(IIJJ)Lnet/minecraft/util/RandomSource; -> seedSlimeChunk check=pure`.
- 시험: `PortSpecRandomReturnTest`(생성물 모양), `PortBridgeLevelgenTest#seedSlimeChunkReturnsTheVanillaLegacyRandomState`(java.util.Random 과 같은 수열·setSeed).
