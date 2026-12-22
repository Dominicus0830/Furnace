# 엔티티가 쥔 부품 (2026-12-22, entity-held-parts)

- Paper `Entity.moveTo(DDDFF)` 는 `preserveMotion` 이 거짓이면 속도를 0 으로 만든다(바닐라에는 없다). `absMoveTo` 는 속도를 건드리지 않는다. 자리를 "재 보는" 코드에 `moveTo` 를 쓰면 엔티티가 멈춘다.
- Paper 는 `moveTo` 끝에서 `setYHeadRot(yRot)` 도 부른다.
- `ItemEntity.getItem()` 처럼 핸들의 스냅숏(`droppedItem()`)을 읽는 손 메서드는 월드 밖 엔티티에서 조용히 null·기본값이 된다. 손 메서드를 쓸 때는 `furnaceNotInWorld()` 갈래를 먼저 본다.
- 낚시찌는 `EntityType.create` 로는 null 이 맞다(바닐라 공장이 `createNothing`). 만들 수 없는 종류와 "공장이 없는 종류"는 다르다.
- `/tmp` 류 probe 를 돌릴 때 shim 조각을 고쳤으면 `fullShellsJar` 를 다시 만들어야 한다. `testClasses` 만으로는 옛 껍데기가 돈다.
