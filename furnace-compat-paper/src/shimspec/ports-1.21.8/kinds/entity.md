# 엔티티 인자·반환(K5) — check=pos·entity 줄에서, 다른 region 은 빌린다

2026-12-05, 값 kind 묶음 스레드(설계 `docs/roadmap/port-kinds-batch-2026-12-05.md`). 영역 5 스레드의 엔티티 인자(check=pos)를 넓혔다.

- NMS 형식: `Entity`·`LivingEntity`·`Mob`·`Player`·`ServerPlayer` — 인자와 반환 모두. 중립 형식은 api `Entity` 핸들 하나(플레이어도 그 핸들).
- 검사: `check=pos`·`check=entity`(kind=entity·child·player, `menulock` 포함). 다른 검사(pure·any·menu)는 거절 — 그 줄은 region 스레드에서 돌지 않는다.
- 인자(서버 `PortGuards.entityArg`): 줄이 받는 쪽(칸·엔티티)의 주인 region 스레드로 옮겨진 뒤 바꾼다. 인자 엔티티·플레이어가 다른 region 에 있으면 **빌린다**
  (RegionBorrow, 빌려 주기로 교착 없음 — PR 751). 빌리지 못하는 고리에서만 `ThreadOwnershipException`. 월드에서 빠진 몹·끊긴 플레이어는 마지막 값 그대로.
  서버 메서드가 받는 형식(Entity·Mob·Targetable·Rider·Player…)은 생성기가 모른다 — 빈 가변 인자 배열 형식으로 호출 자리에서 추론해 맞지 않으면 PortRefused
  (예: 서버가 `Entity` 만 받는 줄에 플레이어 → 정직한 거절. 서버가 `Rider`·`Targetable` 로 받으면 플레이어도 된다).
- 반환(서버 `PortKinds.entityOut` → 호환 `Peers.entityOf`): 서버 엔티티·플레이어 → api 핸들(다른 region 이면 빌림) → 그 엔티티의 NMS 껍데기
  (`CraftEntity#getHandle` — Paper 처럼 같은 엔티티는 같은 객체). null 은 null. 월드에서 빠진 엔티티를 돌려주면 거절(Paper 는 남은 객체를 준다).
- 줄 예: `2-entity-core.ports` — `Entity#hasPassenger`·`getFirstPassenger`·`getRootVehicle`·`isPassengerOfSameVehicle`, `Mob`·`Pig`·`AbstractHorse`·`Strider#getControllingPassenger`.
- 시험: `PortSpecEntityArgTest`(규칙·생성물 모양), `PortBridgeEntityArgsTest`(서버와 같은 값, 같은 NMS 객체, 플레이어 인자, 다른 region 빌림), 예전 `PortBridgeEntityArgTest`(check=pos).
- **`players` 표시(2026-12-23):** `kind=entity check=entity` 줄 끝에 `players` 를 붙이면 접속한 플레이어 받는 쪽도 된다. 서버 플레이어는 서버 `Entity` 의 하위가 아니라서,
  생성 구현이 `PortGuards.onPlayer` 로 주인 스레드에 간 뒤 `server.port.PlayerLines` 의 같은 이름 정적 메서드(첫 인자 = 서버 플레이어, 바닐라 ServerPlayer 의 재정의 순서)를 부른다.
  표시가 없는 줄은 지금처럼 플레이어를 거절한다. 시험: `PortBridgePlayerReceiverTest`(`Entity`·`LivingEntity` 스텁을 전부 플레이어에게 불러 본다).
