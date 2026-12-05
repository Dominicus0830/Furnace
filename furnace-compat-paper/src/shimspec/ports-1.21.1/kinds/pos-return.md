# 반환 kind=BlockPos, check=any 의 자리 인자

2026-12-05, 영역 5·6 스레드.

- 서버 메서드가 `Pos` 를 돌려주면 다리는 `BlockPos.asLong`(서버 `Pos.asLong`) 으로 넘기고 호환 스텁이 `BlockPos.of(long)` 으로 되살린다 — 바닐라 BlockPos 와 같은 비트 폭(x·z 26비트, y 12비트). 서버 쪽 반환형은 `Pos` 여야 한다.
- `check=any` 줄도 자리(BlockPos) 인자를 받는다 — 자리는 소유가 아닌 **데이터**로만 쓰이고(서버 `Pos` 로 바뀜) 스레드 규칙은 any 그대로다. 소유 검사가 필요한 자리 읽기는 `check=pos`.
- `PortImplOwnerFirstTest` 는 any 줄의 `new Pos(...)`(불변 레코드 생성자)만 예외로 본다.
- 줄 예: `class net.minecraft.world.level.border.WorldBorder = world.WorldBorder kind=value:v2` / `clampToBounds(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/core/BlockPos; -> clampToBounds check=any`.
- 시험: `PortSpecPosReturnTest`, `PortBridgeLevelReadsTest#worldBorderClampToBoundsMatchesTheVanillaFormula`.
