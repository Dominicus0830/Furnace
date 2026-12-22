# 2026-12-22 드래곤·위더·엔티티 용기 함정

- **생성기가 채운 던지는 몸통은 진행률에 안 잡혔다.** `ShimMethodCount` 는 `NmsShell.unsupported` 만 센다. 새 던지는 꼴을 만들면 세는 도구도 같이 고치거나 `@NmsUnlinked` 를 쓴다.
- **몹이 필드로 쥔 안쪽 목표는 실제로 읽어 봐야 드러난다.** `SkeletonHorse.skeletonTrapGoal` 은 "됨"으로 세졌지만 부르면 형이 맞지 않아 던졌다. `GoalClasses.MOB_OWN` 에 서버 안쪽 클래스와 바닐라 클래스를 짝지어 적는다.
- `ShellMerge` 가 "이미 상위에서 된다"고 볼 때 추상 선언까지 치면 Paper 의 진짜 몸통이 빠진다. 몸통이 있는 선언만 친다.
- 노 젓는 상태(`getPaddleState`)는 바닐라에서 조종하는 이가 타고 있어야 참이다. 빈 배로 시험하면 늘 0 이 맞다.
- Bukkit 쪽 `CraftInventory.getMaxStackSize()` 는 늘 64 를 준다(Paper 는 용기 값 99). 이번에 바꾸지 않았다.
- 공용 서비스 `level.services()` 는 서버 안에서도 보호돼 있다. 플레이어를 돌 때는 `level.forEachPlayer`.
