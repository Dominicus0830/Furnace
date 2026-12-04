# 월드 밖 NMS 엔티티의 엔티티 번호 (2026-12-04)

바닐라 `Entity` 생성자는 만들 때 번호(`ENTITY_COUNTER`)를 받고, 월드에 넣은 뒤에도 같은 번호다. 그래서 `EntityType#create` 로 만든 엔티티의 `getId()`·Bukkit `getEntityId()` 는 넣기 전에도 값이 있다. 지난 구현(2026-11-27)은 "넣을 때 정해진다"며 오류를 냈는데, Paper 와 어긋나 맞췄다.

## 구조
- `ChunkInternals#reserveEntityId(World)`: 서버 전역 발급기(`World#entityIds`, 월드끼리 공유)에서 번호 하나를 잡는다. shim `Entity.Detached` 생성자가 만들 때 한 번 부른다 — 바닐라와 같은 때·같은 차례(만든 엔티티마다 1씩 늘어난다).
- `EntityOp.EntityId(id)`: 조작 목록의 **맨 앞 묶음**(`EntityRandom` 과 함께, 순서는 아무래도 좋다)에만 온다. 서버 `createNmsEntity` 가 맨 앞 묶음을 읽어 번호·난수 씨앗으로 엔티티를 만든다. 맨 앞 묶음 밖이면 `IllegalArgumentException`.
- 번호를 쓰는 방법: `ChunkLevel.withEntityId(id, make)` 가 `nextEntityId()` 가 한 번 그 번호를 돌려주게 한다(`withRandomSeed` 와 같은 모양의 한 번짜리 스레드 지역값 — 생성자 안에서 만드는 다른 엔티티는 평소대로 새 번호). `RegionLevel`·`SandboxLevel`·기본 `ChunkLevel` 세 구현이 모두 따른다. 번호가 낭비되지 않는다(발급기를 두 번 부르지 않는다).
- 빈 레벨 세션의 엔티티도 같은 번호를 쓴다(`EntityState#id()` 가 월드 밖 핸들과 같은 값).
- 월드 밖 핸들 `DetachedEntityHandle#entityId()`: 넣는 중·넣은 뒤엔 서버 엔티티(`target`)의 번호, 아니면 만들 때 잡은 번호.

## 함정
- 번호가 `EntityRandom` 이 없는 엔티티 난수의 씨앗이기도 하다(`RandomSource.createFor(id, ENTITY)`). 예약한 번호로 만들어 넣으므로 넣은 엔티티의 난수·UUID 는 번호에서 결정된다(씨앗이 없을 때).
- 엔더 드래곤은 본체+파트 8 = 9개를 연달아 잡는다(`reserveEntityId(world, kind)` 가 개수를 정하고 `nextEntityIds(9)` 도 같은 예약을 쓴다. 개수가 다르면 IllegalStateException). 넣은 뒤 번호가 바뀌지 않는다(시험).
- 다른 월드에 넣어도 발급기가 서버 전역이라 번호가 겹치지 않는다.
