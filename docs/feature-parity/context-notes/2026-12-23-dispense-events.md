# 발사기 동작의 이벤트·손 아이템 다시 보내기 (2026-12-23)

- `CraftEventFactory#handleBlockDispenseEvent` 와 `CraftBlockProjectileSource(DispenserBlockEntity)` 가 없어, 플러그인이 만든 `ProjectileDispenseBehavior` 가 서버 발사기에서 예외를 냈다. 이제 쏜다(`DispenserRegistryShellTest`).
- `@NmsPaperBody` 는 NMS 범위 밖 클래스(`org/bukkit/craftbukkit/event/…`)에서는 몸통이 들어오지 않고 조용히 손 몸통이 남는다 → 손으로 적었다.
- 참조 틀(`ref`)의 인터페이스에는 필드를 적지 못한다(`DispenseItemBehavior.NOOP` 은 이름으로 읽음).
- 남은 것: 제네릭 인터페이스 틀에 메서드가 없으면 구현 클래스에 다리 메서드가 안 생긴다(`GameEventListener.Provider#getListener` 를 인터페이스로 부르면 던짐 — 스컬크 블록 엔티티). 틀에 적으면 스컬크 4종과 `EntityType` 의 연결을 손으로 적어야 한다.
