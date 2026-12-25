# null=<n> — 바닐라가 null 을 받는 엔티티 인자

2026-12-06, 엔티티 API 스레드(엔티티 스레드 요청). 엔티티 인자(K5, `entity.md`)는 null 이면 NullPointerException 으로 거절했다. 바닐라에는 null 을 받는
멤버가 많아(대상 지우기·탑승 풀기 등) 줄 끝에 `null=<n>`(0부터 센 인자 번호)을 적으면 그 인자만 null 을 그대로 넘긴다.

- 받는 것: 엔티티 인자(`Entity`·`LivingEntity`·`Mob`·`Player`·`ServerPlayer`)만. 다른 kind 나 범위 밖 번호면 생성기가 거절.
- 호환 쪽: `Peers.entityOrNull` — null 은 null, 나머지는 `Peers.entity` 와 같다.
- 서버 쪽: `PortGuards.entityArgOrNull` — null 은 null, 나머지는 `PortGuards.entityArg`(빌림·형식 추론 그대로). 서버 메서드가 null 을 받는지는 줄을 쓰는 쪽이 바닐라와 견줘 확인한다.
- 줄 예: `  setTarget(Lnet/minecraft/world/entity/LivingEntity;)V -> setTarget check=entity null=0`
- 시험: `PortSpecNullArgTest`(규칙·생성물 모양).
