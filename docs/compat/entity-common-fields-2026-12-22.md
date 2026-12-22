# 모든 엔티티 공통 필드, 효과·속성·전투 기록 (2026-12-22)

여러 종류가 함께 쓰는 값을 서버에 이었다. 종류별 필드 표(`NamedEntityFields`)가 답하기 전에 `CommonNamedFields` 가 먼저 본다. 호환 쪽은 `NmsEntityCommonFields` 다.

## 태어난 이유(`Entity.spawnReason`)
전에는 껍데기 객체에 따로 든 손 필드였고, 서버 값과 어긋날 수 있었다. 지금은 월드에 넣은 엔티티면 서버 값이다.

- 월드 밖: 플러그인이 쓴 값, 없으면 저장에서 읽은 값, 그것도 없으면 null.
- 월드 안: 서버 값(정해지지 않았으면 DEFAULT).
- 넣을 때 준 이유(`addFreshEntity(entity, reason)`)는 스폰 이벤트에 실린다. 엔티티에 이유가 이미 있으면 그 값은 바뀌지 않는다. 예: CUSTOM 으로 태어난 돼지를 저장했다가 다시 놓으면 이벤트는 DEFAULT, 돼지의 이유는 CUSTOM 이다.
- 저장에 이유가 없으면 Paper 처럼 짐작한다. 스포너 표시가 있으면 SPAWNER, `PersistenceRequired` 가 아닌 동물이면 NATURAL, 나머지는 DEFAULT.
- 그 짐작에 쓰는 `Paper.FromMobSpawner`·`Paper.FromNetherPortal` 을 서버가 저장하고 읽는다. 전에는 저장하지 않았다.

## 자리와 상자
- `setBoundingBox` 는 서버 상자를 바꾼다. 바닐라처럼 다음에 자리가 바뀌면 다시 계산된다.
- `origin`·`originWorld` 는 서버의 태어난 자리다.
- `pistonDeltas` 는 서버 배열 그대로다. 월드 밖에서는 사본을 들고 있다가 넣을 때 옮긴다.

## 효과
- `addEffect(…, fireEvent=false)`: 이벤트 없이 건다. `removeEffectNoUpdate`: 이벤트를 내고 목록에서만 뺀다. 둘 다 월드에 있고 접속한 플레이어가 아닐 때만 되고, 아니면 `UnsupportedNmsCall`.
- `effectsDirty`: 서버는 효과를 바꾼 자리에서 바로 정리하므로 읽으면 늘 거짓이다. 참을 쓰면 그 자리에서 투명·입자를 다시 맞춘다.
- `refreshDirtyAttributes`: 최대 체력·최대 흡수를 넘은 값을 자른다. 바닐라의 "바뀐 속성" 표는 없지만 넘친 값은 속성이 바뀐 뒤에만 생겨 결과가 같다.
- 효과 구름의 `potionContents` 는 저장 꼴로 주고받는다.

## 속성
`AttributeInstance` 와 `AttributeMap` 의 저장·읽기·통째 복사·등록. 저장에는 바닐라처럼 영구 수정자만 들어간다. 복사(`replaceFrom`)는 영구인지 임시인지까지 옮긴다.
다른 스레드에서 부르면 `UnsupportedNmsCall` 이다. 손잡이를 만든 뒤 새로 등록한 속성도 이제 바로 보인다.

## 전투 기록
`getCombatTracker()` 는 서버 생물의 전투 기록을 보는 객체 하나다(`NmsLinkedCombatTracker`). 몹도 바닐라처럼 산 생물에게 맞으면 전투에 들어가고 20틱마다 끝났는지 본다. 길들인 동물의 사망 문구가 이것을 쓴다.

## 그 밖
- 알레이(1칸)·약탈자(5칸)의 가방, 화살이 박히는 소리, 액자의 지도 번호, 양의 풀 먹기 틱, 손·갑옷의 지난 장비.
- 화살 소리를 플러그인 이름공간으로 정하면 저장이 `minecraft:이름공간:이름` 으로 깨지던 것을 고쳤다.
- 액자의 `cachedMapId` 에 든 아이템과 다른 번호를 쓰거나, 플레이어가 아닌 생물의 회전 공격 값을 쓰면 `UnsupportedNmsCall`.

## 남은 것
- Paper 의 비공개 형이 필요: `Phantom.attackPhase`, `MobEffectInstance.blendState`.
- 목표 안쪽 필드까지 이어야 함: 벌의 꽃가루·벌집·꽃 목표.
- 서버에 값이 없음: `collidableExemptions`(Bukkit API 로도 빈칸), `preserveMotion`, `activeLocationDependentEnchantments`, `Zombie.babyModifier`.
- 살아 있는 집합이 필요: `AbstractArrow.piercingIgnoreEntityIds`, `AttributeMap` 의 바뀐 속성 표 두 개와 `AttributeSupplier` 생성자.
- 서버 안쪽: moonrise 필드, `ServerChunkCache.distanceManager`, `GameRules`, `ProtoChunk.carvingMasks`.

시험: `o3/EntityCommonShellTest`(`ShimEntityCommonProbe`).
