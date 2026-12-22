# 12-22 ItemsAdder 시험에서 남은 두 가지 (물 흐름 이벤트·옛 InventoryView 호출)

## 1. 물이 안 올라온 옆 청크로 흐르려 함 → 플러그인 BlockFromToEvent 가 "the chunk is not loaded"
- 증상: 새 월드 + 봇 순간 이동 때 region 스레드에서 ItemsAdder 의 BlockFromToEvent 처리기가 목적 칸을 읽다 수천 번 실패(청크 가장자리 x=…15 → 다음 청크).
- 원인: `FluidTicker` 가 옆 칸을 `getBlockState` 로 읽어 안 올라온 청크는 void_air(공기) → 흐를 수 있다고 보고 이벤트를 냈다.
- Paper 1.21.1(`FlowingFluid` 바이트코드): "Prevent chunk loading from Fluid Flowing" 패치로 `getBlockStateIfLoaded` 를 네 곳에서 쓴다 —
  `spreadToSides`·`getNewLiquid`(옆 네 칸)·`getSpread`·`getSlopeDistance`. null(안 올라옴)이면 그 방향을 건너뛴다. 아래로 흐르기(`spread`)는 그대로 `getBlockState`.
- 고침: `FluidTicker.stateIfLoaded`(-1 = 안 올라옴)로 같은 네 곳. 시험 `FluidUnloadedNeighbourTest`.
- 더 근본 차이(이번에 안 고침): 바닐라는 청크가 BLOCK_TICKING 에 오르기 전에 둘레 1청크가 FULL 이 되기를 기다린다(`ChunkMap.prepareTickingChunk`,
  Paper 는 `NewChunkHolder.isTickingReady`). Furnace `Region.blockTicking` 은 이웃 로드를 안 본다. 넣어 보면 `BlockTickRangeTest` 등 8개가 깨진다 —
  시험이 장치 청크만 따로 올리고, `/forceload`(`World.setChunkForced`)도 바닐라와 달리 둘레 2청크를 올리지 않기 때문. 티켓·로드 범위부터 바닐라로 맞춰야 하는 설계 일.

## 2. 옛 플러그인의 InventoryView 호출 → IncompatibleClassChangeError
- 증상: ItemsAdder 끌 때 `Found interface org.bukkit.inventory.InventoryView, but class was expected`.
- Paper 1.21.1 `Commodore.CLASS_TO_INTERFACE`(api-version 과 상관없이 모든 플러그인): InventoryView → CraftAbstractInventoryView,
  Villager$Type·Villager$Profession·Frog$Variant·Cat$Type·MapCursor$Type·PatternType → "NOP". 규칙: `INVOKESPECIAL`(·핸들 H_INVOKESPECIAL)은 주인을 대신할
  클래스로, 나머지는 `INVOKEVIRTUAL`→`INVOKEINTERFACE`(핸들 H_INVOKEVIRTUAL→H_INVOKEINTERFACE)·인터페이스 표시. 상위 클래스도 바꾼다(`visit`).
- 고침: `compat/nms/ApiInterfaces`(같은 표), `NmsClassTransformer` 거름 이름에 더함. 시험 `ApiInterfacePluginTest`(고치기 전엔 "has interface … as super class").
- 금 파일 `scene-compat-asm-prefilter` 갱신: 거름 이름이 늘어 IF 0.12.2·XSeries 14.0.0·helper 5.6.14 의 거름 통과 수가 늘고, IF·XSeries 는 바뀐 클래스가 1개씩 늘었다(옛 API 로 컴파일된 호출).
