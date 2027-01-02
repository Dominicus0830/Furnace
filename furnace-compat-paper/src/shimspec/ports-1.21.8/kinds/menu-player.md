# check=menu 줄의 인자 — 값 kind·BlockPos·플레이어(엔티티)

2026-12-05, 값 kind 묶음 스레드(아이템 스레드 요청, 코디네이터 경유).

- 창 줄(`kind=menu`, `check=menu`)이 원시형·String 밖에 값 kind(UUID·dir·enum·vec3·nbt·item·text·sound), 레벨 없는 `BlockPos`, 엔티티·플레이어 인자를 받는다.
- 플레이어 인자 → 서버 메서드가 `MenuPlayer` 를 받으면 그 플레이어 연결의 MenuPlayer(`Player.InventoryHost#menuPlayer`). 창 주인이면 이미 쥔 메뉴 잠금 안이다.
- **다른 플레이어여도 된다(Paper 처럼).** 그 플레이어의 메뉴 잠금을 줄이 끝날 때까지 쥔다 — 생성 몸통이 엔티티 인자가 있는 줄을 `PortGuards.argScope()` 로 감싸고,
  `PortGuards.menuPlayerArg` 가 잡은 잠금을 구간이 닫힐 때 푼다. 잡는 규칙은 MenuLock R2: 바로 잡히면 통과, 기다려야 하면 두 플레이어가 이 스레드 region 에
  있어야 하고(빌림 포함) 아니면 ThreadOwnershipException(서로 반대 순서로 기다리는 고리를 막는다 — 유일한 거절).
- 접속이 끊긴 플레이어는 MenuPlayer 가 없어 PortRefused. 서버 메서드가 `MenuPlayer` 가 아닌 형식(Entity·Player…)을 받으면 K5 엔티티 인자 규칙([entity.md](entity.md)).
- 정적 줄의 플레이어 인자(`isValidQuickcraftType(I, Player)`)는 아직 — 받는 쪽이 없어 잠금·스레드를 정할 곳이 없다.
- 줄 예: 아이템 스레드가 넣는다(`AbstractContainerMenu#stillValid`·`clickMenuButton`·창마다 `removed`·`quickMoveStack` 등). 시험: `PortSpecMenuPlayerTest`(생성 몸통 모양), `PortBridgeMenuPlayerArgTest`(잠금 쥐고 풀기).
