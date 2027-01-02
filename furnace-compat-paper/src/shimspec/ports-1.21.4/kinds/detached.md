# 레벨에 넣기 전 엔티티 (`detached=read` · `detached=write`, 2026-12-27)

`EntityType#create` 로 만들고 아직 레벨에 넣지 않은 엔티티에게도 이식 줄을 부를 수 있게 하는 표시다. 표시가 없는 줄은 전처럼 거절한다.

- `kind=entity`(`child` 포함) `check=entity` 줄 끝에 붙인다. 생성기 규칙은 `PortSpec`, 시험은 `PortSpecDetachedLineTest`.
- 넣기 전 엔티티 뒤에는 서버 엔티티가 하나 있다(`ChunkInternals.DetachedEntityData`, 어느 월드에도 속하지 않는다). 줄은 그 엔티티에서 **같은 서버 메서드**를 돈다.
- `detached=read`: 값을 읽기만 한다. 기록하지 않는다.
- `detached=write`: 그 자리에서 돌고 `EntityOp.PortCall` 로 기록한다. 레벨에 넣을 때 진짜 엔티티에서 같은 순서로 다시 돈다. 난수는 같은 씨앗에서 시작하므로 두 번 모두 같은 값이 나온다.
- 붙이면 안 되는 줄: 월드·이웃 엔티티·청크를 보는 줄(`checkDespawn` 등), 다른 엔티티를 인자나 반환으로 쓰는 줄, 패킷이나 이벤트를 내보내는 줄.
- 기억(Brain)·탈것 조종(ItemBasedSteering)·목표(Goal)의 값은 이식 줄이 아니라 `EntityEdit` 이 같은 방식으로 다룬다(`DetachedEntityData.readEdit`, `EntityOp.Goal*`).
- 시험: `NmsDetachedPortsTest`, `ShimBrainProbe#detached`(전체 껍데기), 모든 몹의 `finalizeSpawn` 은 `ShimRegenProbe#mobs`.
