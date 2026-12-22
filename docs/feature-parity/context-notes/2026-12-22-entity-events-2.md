# 부르지 않던 엔티티·플레이어 이벤트 둘째 묶음 (2026-12-22)

이벤트 24개를 Paper 1.21.1 바이트코드와 같은 자리에서 부른다. 앞 묶음은 `2026-12-22-entity-events-1.md`.

## 자리와 순서
- `EntityAddToWorld`·`EntityRemoveFromWorld` 는 짝이 맞아야 한다. 구역이 엔티티를 넘겨받는 것은 월드를 들고 나는 것이 아니므로 `Entity.worldKnown`·`Player.worldKnown(world, events)` 로 마지막에 알린 월드를 기억한다. 스폰 이벤트 안에서 지워진 엔티티는 들어온 적이 없다.
- 플레이어를 구역에서 떼는 코드(`detachForDimensionChange`)는 같은 월드 안의 먼 이동에도 쓰인다. 그래서 나감 이벤트는 도착했을 때(나감, 들어옴 순서), 죽음, 끝 크레딧, 퇴장에서 부른다.
- `EntityInsideBlock` 은 Paper 의 `Block.entityInside` 를 재정의한 블록 24종에만 부른다(`InsideBlocks`). 공기나 돌 안에서는 부르지 않는다.
- `EntityPathfind` 앞에 Paper 의 월드 경계 검사가 있다. 경계 밖 목적지는 이벤트 없이 빠진다.
- 엔티티를 향한 길찾기는 `moveToEntity(Entity, speed)` 로 한다. 자리만 넘기면 표적 엔티티를 이벤트에 실을 수 없고, 땅 위 길찾기의 목적지 보정도 빠진다.
- `SlimeSplit` 은 수를 정한 뒤 한 번, 이어 `EntityTransform(SPLIT)` 이 만든 것 전부를 실어 한 번 불린다.
- `PlayerOpenSign`(Paper)과 `PlayerSignOpen`(Bukkit)은 Furnace 이벤트 하나에 이어져 있다.

## 함정
- 슬라임 이벤트 넷은 `SlimePathfindEvent` 의, 탈것 충돌 둘은 `VehicleCollisionEvent` 의 처리기 목록을 같이 쓴다. 시험 플러그인은 부모만 듣는다.
- `PlayerAdvancementCriterionGrantEvent` 는 생성자가 플레이어의 진행을 읽는다. 시험 서버에는 데이터 팩이 없어 그 순간만 조회를 바꿔 끼운다(`EventBridgeTest.withAdvancementProgress`). 작은 데이터 팩을 만들어 걸면 JVM 전체의 태그가 바뀌어 같은 JVM 의 다른 시험(`FoodToolComponentTest`)이 깨진다.
- 경험치 구슬은 번호 차가 40 의 배수일 때만 합쳐지고, 태어날 때 흩어진다. 시험은 번호를 직접 주고 첫 훑기에서 본다.
- 화살 태그(`#minecraft:arrows`)는 바닐라 데이터가 있어야 읽힌다. 태그 없이 고르기를 시험하려면 쇠뇌와 폭죽을 쓴다.

## 같이 고친 것(바닐라와 달랐던 것)
- 플레이어가 압력판·철사 덫을 밟아도 처음 눌림이 일어나지 않았고, 위더 장미가 플레이어에게 시듦을 걸지 않았다. `Region.checkInsideBlocksPlayer` 가 이제 엔티티와 같은 처리를 한다.
- 갈라진 슬라임이 이름·AI 꺼짐·무적을 물려받지 않았다.

## Paper 와 다르게 남은 것
- 엔더 드래곤의 몸 조각을 때리면 `PrePlayerAttackEntity` 가 없다(조각에 손잡이가 없음).
- 죽은 지 20틱이 안 된 표적을 때리면 `PrePlayerAttackEntity` 가 없다.
- 거미줄·달콤한 열매 덤불의 느려짐은 플레이어에게는 클라이언트가 계산한다. `EntityInsideBlock` 을 취소해도 느려진다.
- Paper 는 `PlayerOpenSign` 의 모든 처리기 뒤에 `PlayerSignOpen` 을 부른다. 여기서는 우선순위마다 섞여 불린다.
