# 월드 밖 NMS 엔티티의 NBT 저장·영속 데이터·getUUID (2026-12-04)

Paper 는 월드 밖 엔티티에도 `Entity#save`·`saveWithoutId`·`getUUID`·`CraftEntity#getPersistentDataContainer` 가 그대로 된다(월드 검사 없음). 지난 구현은 모두 `UnsupportedNmsCall`/`UnsupportedFeature` 였다.

## 구조
- **세션 엔티티가 기준**: 서버 빈 레벨 세션(`DetachedEntityData`)의 엔티티가 지금까지 재생한 상태를 갖는다(자리·UUID·이름·영속 데이터…). 저장은 그것을 저장한다.
  - `DetachedEntityData#save(withId)`: `withId` 면 서버 `Entity#save()`("id"+승객), 아니면 `DataCommands.entityData`(`/data get entity` 와 같은 내용 — 월드 안 `saveWithoutId` 와 같은 길). 저장하지 않는 종류는 null → shim 이 거짓.
  - shim `Entity#save`: 지워졌거나 탈것에 탔으면 거짓(바닐라 `save` 와 같다), `saveAsPassenger` 는 탈것에 타도 저장. 월드 안과 같이 Paper 가 더하는 Bukkit·Spigot·Paper 키는 없다.
- **승객이 달린 월드 밖 엔티티의 저장은 `UnsupportedNmsCall`**(Passengers 가 조용히 빠지지 않게 — 탑승 묶음에서 승객 저장까지 채운다). 바닐라 `save` 는 탈것에 탄 엔티티면 거짓·아니면 `saveAsPassenger`(Paper 소스 확인).
- **영속 데이터**: `DetachedEntityData#persistentData()`(사본 보기)·`#editPersistentData(콜백)`. 편집은 **사본에 콜백을 돌려 보고 성공해야** 세션 엔티티에 반영한다(콜백이 던지면 세션과 호출 기록이 어긋나지 않는다). 반영한 영속 데이터 전체를 `EntityOp.SetPersistentData(values)` 로 기록하고(`Backing#recordApplied` — 이미 세션이 받은 조작은 다시 재생하지 않는다), 넣을 때 서버가 새 엔티티의 영속 데이터를 그 값으로 바꾼다(`Entity#replacePersistentData` — load 가 BukkitValues 를 읽는 것과 같은 규칙, 비면 없앰). 콜백은 한 번만 돈다(넣을 때 다시 부르지 않는다).
- `DetachedEntityHandle#persistentData/editPersistentData(Now)`: 넣는 중·넣은 뒤는 서버 엔티티로, 넣는 중 서버 엔티티가 정해지기 전은 `UnsupportedFeature`(쓰기 봉인과 같은 규칙).
- `getUUID`: 바닐라 생성자가 UUID 를 고르므로 월드 밖에서도 값이 있다(세션 엔티티가 같은 씨앗으로 먼저 고른 값 = 넣은 엔티티의 UUID). 지난 PR 이 UUID 를 미리 정하게 했는데 NMS `getUUID` 만 옛 오류가 남아 있었다.

## 아직 안 되는 것
`readNbt`·`editNbt`(Furnace 핸들 API 의 NBT 읽기·쓰기), 스케줄러, 인벤토리, Mob AI.
