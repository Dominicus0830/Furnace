# 주인 없는 객체와 블록 우클릭 shim (2026-12-23)

- `new StatsCounter()`·`new RecipeBook()` 은 서버와 무관한 제 칸을 든다. 손 생성자를 두면 생성기 전용 생성자(`ShimCtor`)가 사라지므로 손 조각에 함께 적는다. 명세의 `<init> -> @hand` 에는 검사 종류(`read=any`)를 붙일 수 없다.
- `new GoalSelector(profiler)` 는 `NmsLooseGoals` 가 바닐라 1.21.1 차례로 돌린다.
- `Inventory#getTimesChanged`: 접속한 플레이어는 서버 `PlayerInventory` 가 칸을 쓴 횟수다. Paper 는 `setChanged` 호출 수라 숫자는 다르다(바뀌었는지 보는 용도).
- `ServerPlayerGameMode#useItemOn`(DemoMode 포함): PlayerInteractEvent → 블록·아이템 반응. Paper 와 다른 점: 손에 든 것과 다른 스택·다른 월드·접속하지 않은 플레이어는 거절, 아이템 사용 통계·발전 과제 기준은 안 건다.
- 전체 껍데기에만 있는 Paper 몸통은 시험에서 이름(반사)으로 부른다 — 시험은 잠금 껍데기로 컴파일한다.
