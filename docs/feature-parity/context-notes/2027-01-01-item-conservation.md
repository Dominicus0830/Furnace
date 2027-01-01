# 아이템 보존 규칙 (1.20.1 에서 옮김)

ver/1.20.1 의 PR 1714·1716·1721·1734 와 그 뒤 몹·엔티티 고침 일부를 1.21.1 에 맞춰 옮겼다. 새 코드가 지킬 규칙만 적는다.

- `ItemStack` 은 불변이다. 바닐라가 "같은 객체를 줄인다"·"onTake 가 받은 스택을 고친다"·Paper 가 "막히면 setCount(0)" 하는 곳은 옮길 때 그 결과를 따로 돌려받아야 한다.
  창 칸은 `Slot.swapTaken`(고쳐진 스택)과 `Slot.takeVoided`(없어진 스택)로 받는다. 칸을 줄인 뒤에는 앞서 읽은 스택을 쓰지 말고 다시 읽는다.
- 플러그인이 막을 수 있는 거래는 자리 확인 → 이벤트 → 옮기기 순서다.
- `PlayerInventory.add` 의 한도는 아이템의 최대 개수와 작은 쪽이다. 창을 닫아 돌려줄 때는 `placeBack`.
- `Container.set` 은 바닐라처럼 용기의 한 칸 한도로 자른다(`clamp`). 제작 격자만 자르지 않는다.
- 죽음의 뒷일(창 닫기·떨구기·비우기)은 플레이어 region 의 다음 작업에서 한다. 퇴장 저장은 그것을 먼저 끝내고 뜨며(`settleDeath`), 자동 저장·되살리기는 끝나기를 기다린다(`afterDeath`).
  퇴장 저장이 뜬 뒤의 죽음은 아무것도 떨구지 않고, 끊긴 플레이어는 맞지 않는다(바닐라는 끊기는 즉시 월드에서 빠진다).
- 되살아날 때 커서와 인벤토리 창의 제작 격자는 떠나는 자리에 떨어진다(바닐라 `Player.remove`).
- 이벤트 앞에서 읽은 스택을 이벤트 뒤에 되쓸 때는 칸에 아직 그 스택이 있는지 본다: 플레이어 칸은 `PlayerInventory.update(칸, 읽은 것, 새 것)`, 화로·양조대 칸은
  `FurnaceBlockEntity.putBack`. 손에 든 것을 쓰는 블록 상호작용은 `PlayerActor` 가 사본을 들고 있다가 `replace` 로 되쓴다. 비교 없는 `inv.set` 은 빈 손에서 시작하는 새 스택에만 쓴다.
- 발사기·공급기·양조 재료 칸은 이벤트 뒤에 그대로 되쓴다 — Paper 도 그렇다.
- 깔때기는 용기 한 칸 한도까지만 넣고 나머지를 남긴다(Spigot SPIGOT-6693, Paper). `setItem` 의 자르기에 맡기면 넘는 몫이 사라진다. 플러그인 GUI 의 용기는 자르지 않는다(한도는 플러그인이 정한다).
- 창의 클릭 하나는 그 칸들의 다른 쓰기와 겹치지 않게 통째로 세운다: 블록에 매인 창은 그 블록의 region, 플러그인 보관함은 `Menu.storageLock`,
  플러그인이 만든 NMS 창은 `PluginWindowGate`, 엔더 상자는 `EnderChestInventory.click`(`AbstractContainerMenu.runClick`). 칸마다 잠그는 것으로는 모자란다.
- 인벤토리 줄은 일을 시작하기 전에 미뤄 둔 소유 작업(`runOwnerTasks`)부터 돌린다 — 플러그인의 쓰기가 뒤에 온 클릭을 덮지 않게.

- 블록 부수기·팔 휘두르기·표지판 글 패킷도 인벤토리 줄에서 돈다(`onBlockLine`·`onLine`). 끊긴 뒤 꺼낸 것과 죽었거나 자는 플레이어의 것은 버린다(Paper `isImmobile`).
- 플러그인의 플레이어 칸 쓰기는 `runOnOwner` 가 아니라 `Player.runOnOwnerNow`, 읽기 직전에는 `Player.claimForItemRead`. 거절은 "끊겼는가"가 아니라
  "퇴장 저장이 떴는가"로 한다(`Player.refusesItemWrites`).
- 플레이어는 새 region 이 `adopt` 하는 순간부터 그 region 이 주인이다. 옮겨지는 중이면 인벤토리 줄은 도착할 때까지 기다린다(`Player.inTransitFrom`).
- 플러그인의 저장 파일 읽기는 접속 해제를 표시한 뒤라면 퇴장 저장이 들어올 때까지 기다린다(`PlayerData.awaitQuitSave`). 접속 해제를 표시하는 스레드는 먼저 `QuitSave.leaving` 을 부른다.
- 떠난 청크는 유예 중에 한 번 저장한다(`Region.saveIdleChunk`). 내릴 때 플러그인이 저장을 막으면 `World.IdleSaveUndo` 로 되돌린다.

## 1.21.1 이 1.20.1 과 다른 곳

- `Container.clamp` 는 용기 한도(99)와 아이템 최대 개수 가운데 작은 쪽이다(`getMaxStackSize(stack)`). 1.20.1 은 용기 한도(64)만 본다.
- 깔때기가 빈 칸에 넣는 수도 아이템 최대 개수까지다. 넘는 몫은 보내는 쪽에 남긴다 — Paper 는 이 몫이 사라진다(일부러 다르게 둠).
- 퇴장 자리에서 접속을 남기는 설정 단계 되돌리기(`switching`)는 자동 저장을 하지 않는다. 다시 들어오면 새 `ConnectionHandler` 라 `quitSaved` 도 새로 시작한다.

## 함께 옮긴 것

- 주민·떠돌이 상인: `Offers` 가 없는 태그를 읽으면 있던 거래를 지우지 않는다. 좀비 주민은 빈 거래 목록도 저장한다.
- 떨어지는 블록은 명령·구조물·직소 블록의 `TileEntityData` 를 받지 않는다(Paper `filter-bad-tile-entity-nbt-from-falling-blocks` 기본값).
- 플레이어를 태운 탈것은 몇 명이 타도 청크에 저장하지 않는다(Paper). 1.20.1 에서 확인한 동작이고 1.21.1 Paper 의 바이트코드는 이번에 열어 보지 못했다(가정).
