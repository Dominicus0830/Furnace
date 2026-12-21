# 엔티티 공통 뿌리 생성자 `Entity(EntityType, Level)` (2026-12-21)

## 1. 문제

전체 껍데기에서 `Entity.<init>(EntityType, Level)` 와 그 위 추상 상위 36개(`LivingEntity`·`Mob`·`Monster`·`Projectile`·`ThrowableProjectile`·
`AbstractMinecart`·`HangingEntity`…)의 같은 모양 생성자가 "옮기지 못한 멤버"였다. Paper 생성자 몸통이 서버에 값이 있는 필드 수십 개
(`id`·`uuid`·`level`·`position`·`bb`·`entityData`…)를 쓰기 때문이다. 이 생성자를 `super(type, level)`·`this(type, level)` 로 타는
다른 모양 생성자(`Snowball(Level, x, y, z)`, `ThrownEgg(Level, LivingEntity)`, `AbstractMinecart(EntityType, Level, x, y, z)` …)와
그것을 부르는 Paper 몸통(`SnowballItem#asProjectile`, `Witch#performRangedAttack` …)이 모두 같은 뿌리에서 막혔다.

구체 종류 클래스(`Zombie`·`Snowball` …)의 `(EntityType, Level)` 는 이미 살아 있었다(T-232 FRESH: 표지를 실어 생성기 전용 생성자로 넘김 →
`EntityType#create` 와 같은 월드 밖 엔티티).

## 2. 바닐라·Paper 사실

- `EntityType#create(Level)` 는 등록된 공장 `Zombie::new`, 곧 `Zombie(EntityType, Level)` 를 부른다. `new Zombie(EntityType.ZOMBIE, level)` 와
  같은 객체다.
- 하위 모양 생성자는 `this(type, level)`/`super(type, level)` 뒤 `setPos`·`setOwner`·필드 쓰기만 더한다. 사슬 끝은 늘 `Entity(EntityType, Level)`.
- Java 생성자 의미: 클래스 C 의 생성자는 C 의 필드 초기화만 하고 나머지는 상위 생성자에 맡긴다.

## 3. 설계

**추상 상위도 FRESH.** 엔티티 종류 클래스(종류 표 `E` 줄)의 상위 사슬에서 Paper·바닐라가 `(EntityType, Level)` 를 선언한 클래스마다
`this(ShimCtor.carrying(new Fresh(type, level)))` 생성자를 만든다. 그러면

- 어느 길(`EntityType#create`, `new 구체(type, level)`, 하위 모양 생성자의 `super(type, level)`)로 와도 `Entity` 손 shim 의 `Detached`(T-212 월드 밖 상태)가 된다.
- 객체의 클래스는 `new` 한 클래스 그대로다(`new Snowball(level, x, y, z)` 는 `Snowball`).
- 사슬을 내려가며 각 클래스의 생성기 전용 생성자가 그 클래스의 생성자 필드(CtorFills)를 넣는다. FRESH 를 받은 클래스 아래 클래스의 필드는 그 클래스의
  (옮겨진) Paper 생성자 몸통이 넣는다 — Java 생성자 의미와 같다.

사슬은 판마다 바뀌므로 명세에 적지 않는다. `ShimSpec#addFreshAncestors` 가 잠금을 풀 때(`ShimLock.resolve` 1a, 서명표로 상위·생성자 확인)와
생성할 때(`ShimGenerator#generate`, 잠금으로) 같은 규칙으로 붙인다. 잠금 파일에는 37줄이 늘었다.

Paper `Entity` 생성자가 하는 일과의 대응(모두 이미 T-212 월드 밖 엔티티가 하던 것):

| Paper 생성자 | Furnace 월드 밖 엔티티 |
|---|---|
| `id = ENTITY_COUNTER.incrementAndGet()` | `Detached.entityId`(넣을 때 서버 번호로 이어짐) |
| `uuid = Mth.createInsecureUUID(random)` | 월드 밖 세션 엔티티의 UUID |
| `defineSynchedData`·`entityData` | 서버 세션 엔티티의 데이터 칸 |
| `setPos(0, 0, 0)`·`level`·`type` | `Detached.x/y/z`·`level`·`type` |

## 4. 월드 밖 객체가 월드에 들어갈 때

T-212 그대로다(설계 `furnace/designs/detached-bukkit-entity-design-2026-11-27.md`, 검토 필수 6개 반영):

1. `level.addFreshEntity(e, reason)` → 넣기 전에 UUID 로 Bukkit 객체를 예약해 스폰 이벤트의 `getEntity()` 도 같은 객체.
2. 월드 밖에서 한 쓰기(자리·주인·효과·탑승 …)를 기록 순서대로 서버 엔티티에 재생.
3. 같은 shim 객체가 그 `CraftEntity` 에 묶인다. `level.getEntity(id)`·`getBukkitEntity()` 가 같은 객체를 준다.
4. 넣기가 취소·실패하면 월드 밖 상태를 그대로 둔다.

함께 고친 차이: Paper `Projectile#getOwner` 는 캐시한 주인 객체가 지워지지 않았으면 그것을 준다 — 아직 월드에 없는 주인도. Furnace 는 UUID 로 레벨에서만
찾아 null 이었다. `Projectile` 손 조각이 `setOwner` 로 받은 객체를 기억하고, `NmsEntityFields#cachedOwner` 가 UUID 가 같고 지워지지 않았으면 그것을 준다.

시험: `EntityCtorShimTest`(전체 껍데기) — `new Snowball(level, x, y, z)` 가 월드 밖 눈뭉치(종류·자리), `addFreshEntity` 뒤 같은 객체가 유효·같은 자리·
`level.getEntity(id)` 와 같음, `new ThrownEgg(level, 월드 밖 좀비)` 의 높이(눈높이 − 0.1)·주인. 생성기 단위 시험은 `ShimGeneratorTest`.

효과(전부-이유 측정 `-PbodyCopiesAllReasons`, 옮기지 못한 멤버): 5,199 → 5,130(−69).

## 5. 다음 단계

**2단계 — 하위 모양 생성자 필드(이 PR, PR 1304 `ctorAfterSuper` 위)**: 생성자가 상위 생성자 호출 뒤에 쓰는 필드를 서버 값에 잇는다.
월드 밖이면 쓰기를 기록했다가 `addFreshEntity` 때 서버 엔티티에 재생한다(1단계와 같은 길).

| Paper 필드 | 서버 값 | 잇는 법 |
|---|---|---|
| `ExperienceOrb.triggerEntityId`(UUID) | 서버 구슬 `triggerEntityId` | 이름 필드(`ExperienceOrb#triggerEntityId`) |
| `ExperienceOrb.spawnReason`(Bukkit 열거형) | 서버 구슬 `spawnReason`(같은 이름 상수 문자열) | 이름 필드 — 서버 `NamedEntityFields` 가 String 필드도 받게 넓힘 |
| `AbstractArrow.firedFromWeapon`(ItemStack, null 가능) | 서버 화살 `getWeaponItem`/`setFiredFromWeapon` | 새 `EntityField.FIRED_FROM_WEAPON`(null ↔ 빈 스택 — 서버 계산에서 둘은 같다) |
| `FireworkRocketEntity.life`(int) | 서버 로켓 `life` | 이름 필드 |
| `FallingBlockEntity.blockState`(BlockState) | 서버 `blockState`(상태 번호) | 이름 필드 + `Block.stateById`/`getId` |

살아난 것(전부-이유 측정, PR 1304 를 합친 상태 5,040 → 4,947, −93): `Arrow`·`SpectralArrow`·`ThrownTrident` 모양 생성자, `ProjectileWeaponItem`·
`CrossbowItem` 쏘기, `ExperienceOrb` 생성자 3개와 `award`, `FireworkRocketEntity` 생성자 4개·`FireworkRocketItem.asProjectile`·마을 주민 축하 행동,
`FallingBlockEntity.fall` 2개. 시험: `EntityCtorProbe` 3)~6)(화살 무기가 넣기 전·뒤 같음, 구슬 경험치·이유·원인 엔티티, 로켓 수명, `fall` 이 칸을 비우고 돌을 든 엔티티를 넣음).

남은 막힘: `FireworkRocketEntity.attachedToEntity`(서버 로켓은 플레이어에만 붙는다 — 아무 생물에 붙는 바닐라 동작을 서버가 먼저 넓혀야 한다, 4개),
`FallingBlockEntity.time·autoExpire·blockData`(저장·틱), `HangingEntity`·`ItemFrame.setDirection`, `Villager.gossips`, `FishingHook` 필드 묶음, `Player` 생성자 필드.

**3단계 — 플러그인이 엔티티 클래스를 상속하기**(T-237, 결정 D3 B: 설계 먼저).

Paper 에서는 플러그인 하위 클래스 객체가 곧 서버 엔티티라 `tick`·`registerGoals`·`hurt` 재정의가 그대로 불린다. Furnace 는 서버 엔티티가 따로 있고
shim 은 그 보기라, 지금은 `NmsLinker` 가 `net.minecraft` 엔티티 상속을 등급 C 로 막는다(이번 단계는 바닐라 클래스의 `new` 만 연다).
열려면 서버가 "이 엔티티의 shim 클래스가 플러그인 클래스이고 이 메서드를 재정의했다"를 알아 바닐라와 같은 자리·차례로 shim 메서드를 부르고,
재정의 안의 `super.x()` 는 서버 기본 몸통으로 돌아오는(다시 걸개를 부르지 않는) 다리가 필요하다. 걸개 목록(틱·목표 등록·피해·상호작용·저장)과
스레드(주인 region 스레드에서만), 성능(재정의 없는 엔티티는 비용 0)이 설계 쟁점이다 — 별도 설계 스레드.
