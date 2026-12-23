# 일부 자리에서만 불리던 이벤트 — 2026-12-23

- 이벤트를 "한 곳에서라도 부르는가"로 세면 빠진 자리를 놓친다. Paper 몸통에서 `CraftEventFactory.call*`·`new *Event` 를 부르는 메서드를 모두 뽑아 서버의 같은 자리와 견줬다.
- 밟기는 `B.physical(level, who, pos, state)` 한 도우미로 묻는다(플레이어는 `PlayerInteractEvent(PHYSICAL)`, 엔티티는 `EntityInteractEvent`). 레드스톤 광석은 켜져 있어도 묻고, 거북 알은 난수를 통과한 뒤에 묻는다.
- `Mob.equipItemIfPossible(stack, item)` 은 못 드는 물건도 **취소된 채로** 이벤트를 부른다. 피글린은 `PiglinAi` 가 먼저 묻고 장비로 들 때는 다시 묻지 않는다(item = null).
- `Mob.canReplaceCurrentItem` 의 공격력 비교는 주 손 수정자를 **속성 종류를 가리지 않고** 모두 더한다(1.21.1 `ItemAttributeModifiers.compute`). 그래서 공격 속도도 점수에 들어가고, 금 칼과 나무 칼은 점수가 같다.
- Paper `Entity.thunderHit` 의 걸린 엔티티 갈래는 닿지 않는 코드다(`BlockAttachedEntity.thunderHit` 이 비어 있다) — 옮기지 않았다.
- 엔더 드래곤 `checkWalls` 는 지울 칸을 먼저 모은 뒤 `EntityExplodeEvent`(yield 0)를 부른다. Paper 는 yield 를 0 보다 크게 바꿨을 때 **부수는 모든 블록에** `TNTPrimeEvent` 를 부르는데(TNT 가 아니어도), 이것은 옮기지 않았다.
- 갑옷 거치대: Paper 는 드롭 목록에 넣으며 칸을 비운 뒤 이벤트를 불러 취소되면 든 것이 사라진다. 여기서는 취소가 아닐 때만 비운다. 부서지는 소리와 별개로 사망 이벤트의 소리가 한 번 더 나는 것은 Paper 와 같다.
- 포화 효과: Paper 는 틱마다 체력 패킷을 다시 보낸다. 클라이언트가 미리 바꾸지 않는 값이라 바뀔 때만 보낸다. 케이크는 클라이언트가 미리 올리므로 늘 다시 보낸다.
- 아직 남은 자리(블록·아이템 쪽): 발사기의 부싯돌·화염구, 가마솥 양동이, TNT 점화.
