# 2026-12-22 엔티티 공통 필드·효과·속성·전투 기록 함정

- **엔티티 손잡이의 속성 목록은 만든 순간 것이다.** `EntityHandle.Living.attribute(a)` 는 스냅샷이라, 같은 손잡이로 `registerAttribute` 를 부른 뒤 물으면 없다고 답한다. 소유 스레드에서는 `EntityStates.hasAttribute`·`attributeKeys` 로 지금 상태를 본다.
- **서버의 화살 소리는 이름공간 없이 든다**(`entity.arrow.hit`). NMS 쪽에서 `minecraft:` 를 붙여 넣으면 Bukkit `getHitSound` 가 "Invalid key" 로 죽는다. 바닐라 이름공간만 떼고 나머지는 통째로 든다.
- **작은 비공개 메서드 하나가 사슬을 막는다.** `LivingEntity#refreshDirtyAttributes` 는 바깥에서 안 보이지만 `onEffectRemoved`·`onEffectUpdated` 가 부른다. 실제로 불러 보는 시험(probe)에서만 드러났다. 막힌 수를 줄인 뒤에는 그 위의 부름도 해 본다.
- **보이는 이름이 있어도 얇은 껍데기에는 없을 수 있다.** 손 shim 안에서 `getMaxAbsorption()` 처럼 전체 껍데기에만 있는 메서드는 컴파일되지 않는다. `getAttributeValue(Attributes.MAX_ABSORPTION)` 이나 Bukkit 엔티티를 거친다.
- **태어난 이유 짐작 때문에 다시 저장한 NBT 에 `Paper.SpawnReason` 이 생긴다.** 읽은 태그와 다시 적은 태그를 그대로 견주는 시험을 새로 쓸 때 이 키를 생각한다.
- Paper 의 비공개 안쪽 형(`Phantom$AttackPhase`, `MobEffectInstance$BlendState`)을 쓰는 필드는 손 접근자의 서명에 적을 수 없어 이을 수 없다.
