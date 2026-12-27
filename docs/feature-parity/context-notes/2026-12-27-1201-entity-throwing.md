# 1.20.1 엔티티 Craft 클래스의 늘 던지는 메서드 (2026-12-27)

범위: `org/bukkit/craftbukkit/entity`, `com/destroystokyo/paper/entity`. 다시 세는 법: `tools/compat/throwing/run.sh`.

- `kind=cond` 인 `getHandle()` 139개는 채울 것이 아니다. NMS 객체의 형이 틀릴 때만 던지는 검사다.
- 늘 던지던 190개 중 대부분은 Paper 생성자 `CraftX(server, nmsEntity)` 였다. `CraftEntity(server, entity)` 가 원래 객체(`Entity#furnaceCraft`)에 "짝"으로 붙어
  새 스냅샷·PDC·스케줄러·마지막 피해를 같이 본다. 새 Craft 클래스를 손으로 쓰면 이 생성자도 같이 넣는다(생성 클래스는 `gen-bukkit-entity-classes.py` 의 `PAPER_CTOR`).
- 이벤트의 `getEntity()` 는 플러그인이 만든 객체가 아니라 원래 객체다(Paper 는 플러그인이 `getBukkitEntity` 를 재정의했으면 그 객체).

## 남긴 것
- `CraftBoat.boatStatusFromNms`·`boatTypeFromNms`·`getTreeSpecies`: `CraftBoat$1` 의 `$SwitchMap` 이 필요(생성기 몫), 껍데기에 `Boat$Type` 이 없다.
- `CraftPlayer.setRealHealth`: Paper 는 `getHealth` 가 읽는 Bukkit 쪽 값만 바꾼다. Furnace 는 그런 값이 따로 없다.
- `CraftPlayer.onEntityRemove`: 플레이어별 "거꾸로 보이기" 표 정리용. Furnace 는 그 상태를 서버가 든다.
- 비공개·패키지 전용(플러그인이 직접 못 부름): 거꾸로 보이기 보조 메서드, `unregisterEntity`, `openCustomInventory`, `PaperPathfinder.toLoc`, `PaperPathResult` 생성자.
- `CraftEntity$1`·`$2`: Paper 의 익명 클래스. Furnace 는 자기 익명 객체를 돌려줘서 이 클래스의 객체가 생기지 않는다.
