# 블록 엔티티 안쪽 상태 잇기에서 나온 함정 — 2026-12-22

- **`Items.X` 상수가 공기로 굳던 버그.** 아이템 레지스트리를 처음 채우는 도중 `HoeItem.<clinit>` 이 `Items.<clinit>` 을 부르면, 아직 안 들어간 아이템 511개(나무 괭이 뒤 전부)가 `Items.BREAD == AIR` 로 끝까지 굳었다. 플러그인이 `Items` 보다 레지스트리(예: `ItemStack.parse`)를 먼저 쓰면 났다. `NmsItems.get` 이 서버 목록에 있는 이름은 `Item.byKey` 객체로 돌려주고, `Item.byKey` 는 다시 불려도 되게 `computeIfAbsent` 를 뺐다. `BlockEntityStateShellTest` 가 지킨다.
- **장식 단지의 흔들린 시각.** 바닐라 `DecoratedPotBlockEntity.triggerEvent` 는 서버에서도 `wobbleStartedAtTick` 을 적는다. 우리 서버는 블록 이벤트만 보내고 값을 안 적었다. `BlockEntity.triggerEvent(BlockLevel, …)` 를 두어 맞췄다.
- **월드 밖 블록 엔티티.** 저장되는 값은 저장 꼴의 같은 칸, 저장 안 되는 값은 그 객체에 딸린 값이다(`NmsDetachedFields` 표). 새 `=> server` 줄을 더하면 이 표에도 한 줄 더해야 월드 밖 `loadAdditional` 이 산다.
- **마법 부여대.** 서버에 블록 엔티티 클래스가 없어 월드에 놓인 것의 이름은 없다. 월드 밖 객체만 이름을 든다.
- `SkullBlockEntity.loadAdditional`·`ConduitBlockEntity.saveAdditional` 몸통은 아직 막혀 있어(머리 프로필 캐시, 수중 신호기 표적) 시험 표에서 뺐다.
