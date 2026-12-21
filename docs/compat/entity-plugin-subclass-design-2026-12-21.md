# 플러그인이 NMS 엔티티 클래스를 상속하기 — 설계 (T-237, 2026-12-21)

엔티티 공통 뿌리 생성자(`docs/compat/entity-root-constructor-2026-12-21.md`, PR 1306)의 3단계. 결정 D3 B("가짜 플레이어 다음에 설계 먼저,
구현은 쓰는 플러그인이 많은 순서로")에 따른 설계다. 가짜 플레이어(`ServerPlayer` 상속 — FAWE·InvSee++·vexbot)는 T-212 갈래라 여기서 다루지 않는다.

## 1. 실제 수요 (표본 100개, 2026-12-21 Modrinth 1.21.1 인기순)

jar 안 클래스(중첩 jar 포함)의 상위 클래스가 `net.minecraft.*` 인 것을 셌다(`/tmp/scripts/supers.py` — 클래스 파일 상수 풀만 읽음).
1.21.1 서버에서 실제로 실리는 모듈만 추리면 엔티티 상속은 이것뿐이다.

| 플러그인 | 1.21.1 모듈의 클래스 | 상위(Mojang 이름) | 재정의 |
|---|---|---|---|
| GSit(인기 상위) | `SeatEntity` | `ArmorStand` | `tick`·`move`·`hurt`·`handlePortal`·`isAffectedByFluids`·`dismountsUnderwater` |
| GSit | `PlayerSitEntity` | `AreaEffectCloud` | `tick`·`handlePortal`·`dismountsUnderwater` |
| GSit | `BoxEntity` | `Shulker` | `handlePortal`·`isAffectedByFluids` |
| LagFixer | `VehicleWrapper$OChestBoat` | `ChestBoat` | (모듈별 차량 최적화) |
| LagFixer | `OptimizedBreedGoal`·`OptimizedTemptGoal` | `Goal` | 몹 목표 — 이미 손 shim 으로 지원(몹 목표 설계 M1~M3) |

GSit 1.21 모듈은 Spigot 이름(`EntityArmorStand`·`l()`=tick·`bP()`=handlePortal·`ec()`=isAffectedByFluids·`bU()`=dismountsUnderwater)으로
컴파일됐고 `SpigotRemapper` 가 Mojang 이름으로 바꾼다(플러그인 자기 클래스의 재정의 이름도 상위 사슬로 바꾼다).

GSit 의 흐름(바이트코드로 확인): `new SeatEntity(location)` → `super(level, x, y, z)`(ArmorStand) → 플래그·각도·속성·태그 →
`player.startRiding(seat, true)`(아직 월드 밖) → Paper 면 `((EntityLookup) level.getEntities()).addNewEntity(seat)`(스폰 이벤트 없음) →
서버가 매 틱 `seat.tick()` 을 부르면 플러그인 재정의가 탄 사람 쪽으로 돈다. `SeatEntity.tick` 은 `super.tick()` 을 부르지 않는다 — 좌석은
물리·나이·불 같은 기본 틱을 아예 하지 않는다(Paper 에서도).

## 2. 지금 막히는 곳

1. **정의:** `NmsLinker` 가 `net.minecraft` shim 을 상속한 플러그인 클래스를 등급 C 로 막는다(`@NmsInheritable` 표시가 붙은 shim 만 연다).
2. **생성:** `ArmorStand(Level, x, y, z)` 생성자는 1단계(PR 1306)로 살아났다 — 월드 밖 엔티티(T-212 Detached)를 만든다.
3. **넣기:** `addFreshEntity`·`EntityLookup.addNewEntity` 가 같은 shim 객체를 서버 엔티티에 묶는다(T-212). 이건 된다.
4. **재정의가 불리지 않는다:** 서버 엔티티는 서버 클래스(`org.domi.furnace.server.entity.ArmorStand`)라 서버 틱이 플러그인의
   `tick()` 을 모른다. 여기가 이 설계의 본체다.
5. **`super.x()` 가 엉뚱한 몸통으로 간다:** 껍데기 `ArmorStand.tick()` 은 Paper 몸통 복사(LivingEntity 틱을 shim 위에서 다시 돌림)일 수 있다.
   월드 안 엔티티의 `super.tick()` 은 "서버의 기본 틱 한 번" 이어야 한다.

## 3. 설계

### 3.1 걸개(override hooks) — 서버 쪽

서버 `Entity` 에 걸개 하나를 둔다.

```java
/** 플러그인 하위 클래스가 재정의한 바닐라 메서드를 서버 차례에 부르는 걸개(없으면 null — 보통 엔티티의 비용은 null 검사 하나). 주인 region 스레드에서만. */
public volatile org.domi.furnace.api.internal.EntityOverrides overrides;
```

`EntityOverrides`(furnace-api internal)는 **재정의된 메서드 집합(비트)** 과 그 메서드마다 부르는 입구를 가진다.
서버는 바닐라가 그 메서드를 가상 호출하는 자리를 "걸개 입구" 로 바꾼다.

| 바닐라 가상 호출 자리 | 서버 입구 | 기본(재정의 없음·`super`) |
|---|---|---|
| `ServerLevel.tickNonPassenger` 의 `entity.tick()` | `ChunkLevel` 틱 고리 | `e.tick()` |
| `Entity.rideTick` 의 `tick()` | `rideTick` | `tick()` |
| `Entity.move(MoverType, Vec3)` 를 부르는 서버 자리(자기 이동·밀림·피스톤) | `e.moveEntry(type, dx, dy, dz)` | `e.move(...)` |
| `hurt(DamageSource, float)`(피해 입구) | `LivingEntity`/`Entity` 피해 입구 | 서버 피해 |
| `handlePortal()`(틱 안) | 서버 포털 처리 | 서버 포털 |
| `isAffectedByFluids()`·`dismountsUnderwater()`·`isPushable()` 같은 참/거짓 질문 | 그 질문을 쓰는 서버 자리 | 서버 값 |

- **비트로 거른다:** 플러그인이 재정의하지 않은 메서드는 걸개가 있어도 기본으로 간다(입구마다 `o != null && o.has(TICK)` 한 번).
- **`super` 다리:** 플러그인 재정의 안의 `super.tick()` 은 shim 의 기본 몸통으로 간다. 월드 안이면 그 몸통은 브리지 연산
  `EntityEdit.DefaultCall(TICK…)` 으로 **서버 기본 몸통을 걸개 없이** 한 번 돈다(재진입 없음 — 다시 걸개를 부르지 않는다).
  주인 스레드에서 불리므로(걸개가 주인 스레드에서 부른다) 넘김 없이 그 자리에서 돈다.
- **예외:** 재정의가 던지면 서버 틱 고리의 기존 처리(엔티티 지우고 로그)와 같다 — Paper 도 그 엔티티 틱 실패로 지운다.

### 3.2 shim 쪽

- **정의 허용:** 엔티티 종류 클래스와 그 추상 상위(1단계의 FRESH 사슬과 같은 집합)에 `@NmsInheritable` 을 붙인다. 생성기(`ShimGenerator`)가
  E 종류 사슬 클래스에 표시를 달고, 표시 조건(메서드 `final` 이 바닐라와 같음)은 생성기 시험이 본다.
- **걸개 대상 메서드의 shim 몸통:** 3.1 표의 메서드는 엔티티 클래스에서 Paper 몸통 복사 대신 "기본 부르기" 몸통을 생성한다
  (`furnaceDefault(Hook.TICK)` — 월드 안은 `DefaultCall`, 월드 밖은 바닐라처럼 아무 일도 없거나 기록). 그래야 하위 클래스의 `super.tick()` 이
  shim 위에서 Paper 틱을 다시 돌리지 않는다.
- **걸개 설치:** 같은 shim 객체를 서버 엔티티에 묶는 자리(T-212 `addFreshEntity`·`addNewEntity`·청크에서 불러올 때는 해당 없음)에서,
  shim 클래스가 플러그인 클래스이면(`getClass().getClassLoader()` 가 플러그인 로더) 그 클래스가 재정의한 걸개 메서드 비트를 반사로 한 번 구해
  (클래스마다 캐시) `EntityOverrides` 를 서버 엔티티에 단다. 바닐라 shim 클래스면 달지 않는다(비용 0).
- **월드 밖에서의 재정의:** 월드 밖 엔티티는 틱이 없다(바닐라도 레벨에 없으면 틱하지 않는다). 참/거짓 질문은 shim 이 직접 답한다(가상 호출).

### 3.3 저장·다시 불러오기

Paper 에서 플러그인 하위 클래스 엔티티는 저장되면 바닐라 종류(`minecraft:armor_stand`)로 저장되고, 다시 불러오면 바닐라 클래스가 된다
(GSit 은 그래서 좌석에 `persist=false`·태그를 달고 시작 때 지운다). Furnace 도 같다: 걸개는 메모리에만 있고 저장하지 않는다.

### 3.4 스레드·성능

- 걸개는 주인 region 스레드에서만 불린다(서버 틱 고리·피해·이동 모두 주인 스레드). 플러그인 재정의가 다른 엔티티를 만지는 것은 지금의
  shim 규칙(주인 스레드 검사·넘김)을 그대로 따른다.
- 비용: 걸개 없는 엔티티는 입구마다 `volatile` 읽기 + null 검사 하나. 틱 고리·이동처럼 뜨거운 자리는 걸개 필드를 평범한 필드로 두고
  설치를 주인 스레드에서만 하면(넣기가 주인 스레드에서 일어난다) `volatile` 도 필요 없다 — 구현 때 재어 정한다.

## 4. 단계 (PR 나누기)

1. **걸개 틀 + tick:** `EntityOverrides`·서버 입구(틱 고리·`rideTick`)·`DefaultCall(TICK)`·설치·`@NmsInheritable` 표시·생성기의 "기본 부르기"
   몸통(tick 만). 시험: GSit 모양 픽스처(`ArmorStand` 를 상속해 tick 에서 세는 플러그인 jar)를 `JarCompiler` 로 만들어 넣고 틱마다 재정의가
   불리는지, `super.tick()` 을 부르면 서버 기본 틱(나이 증가)이 한 번 도는지.
2. **나머지 GSit 걸개:** `move`·`hurt`·`handlePortal`·`isAffectedByFluids`·`dismountsUnderwater`. 시험: 재정의한 `hurt` 가 거짓이면 피해 없음,
   `move` 가 비면 밀어도 안 움직임, 물에 넣어도 `dismountsUnderwater` 대로.
3. **GSit 실물 기동 시험:** 표본 jar 를 오프라인 서버에 올려 `/sit` 로 앉기·일어서기(로컬 기동법은 `furnace-plugin-boot-fixes-1221` 메모).
4. **다음 수요 순:** LagFixer `ChestBoat`(차량 재정의 목록을 그때 잰다), 몹(`registerGoals`·`customServerAiStep` — 시민 NPC 류, 표본에는 없음).

## 5. 함께 미룬 것 (같은 갈래, 이 설계와 별개)

- **액자 `HangingEntity.direction`:** 월드 밖 걸이 엔티티의 `pos` 쓰기·`recalculateBoundingBox`(자리를 상자 가운데로)가 서버 계산이라,
  월드 밖 자리를 서버 샌드박스에서 받아 오는 설계가 먼저다(닫힌 효과 어림 18 — 액자·그림 생성자, `setItem`, `HangingEntityItem.useOn`).
- **주민 `Villager.gossips`:** Paper `GossipContainer` 는 공개 필드 `gossips`(Map) 까지 있어 서버 소문 보관함에 잇는 보기가 메서드 10여 개 +
  필드 보기가 필요하고, `Villager` 생성자는 final 필드 쓰기라 살아나지 않는다(닫힌 효과 어림 12, 대부분 서버가 이미 도는 AI 행동).
  효과 대비 일이 커서 뒤로 미룬다.

## 6. 구현 현황 (2026-12-21)

- **1단계 PR 1310:** 서버 `EntityHooks`(서버 쪽 추상 걸개, `api.internal` 을 서버 엔티티가 직접 보지 않게 — 어댑터 경계)와
  다리 `ChunkInternalsImpl.OverrideHooks`(api `EntityOverrides` 감쌈, 비트 값 같음은 `EntityHooksBitsTest`). tick 걸개·`DefaultCall`·
  엔티티 사슬 shim `@NmsInheritable`.
- **2a PR 1311:** `rideTick`·`move`·`handlePortal`·`isAffectedByFluids`·`dismountsUnderwater`.
- **2b PR 1312:** `hurt`. 서버 `Entity.hurt/hurtBy/hurtByVia` 를 final 입구로 두고 하위 클래스 몸통은 `hurtBody`·`hurtByBody`·`hurtByViaBody`
  (42개 이름 바꿈). `LivingEntity.hurtBySource` 도 걸개를 거친다. `hurtDefault` 는 깊이 셈으로 몸통 안 입구 호출이 다시 걸개로 가지 않게 한다.
  플러그인이 만든 피해 원인은 서버 `ApiDamage.source` 로 다시 만든다.
- **3단계(GSit 3.9.0 실물):** 기동·`SeatEntity` 진짜 하위 클래스 정의까지 됨(심볼 143 중 140 shim 있음). 고친 것: 플레이어 `getVehicle`,
  `ServerCommonPacketListenerImpl.connection` 공개, 월드 밖 엔티티의 포트 `set*` 호출을 넣기 직후(스폰 이벤트 전)로 미뤄 다시 부르기
  (`Peers.deferDetached` → `EntityOp.AfterInsert`). 아직 `/sit` 이 막히는 곳:
  - (4단계, 이 묶음에서 채움) 월드 밖 `LivingEntity#getAttribute` — `AttributeInstance.furnaceOfDetached` 가 `DetachedEntityHandle` 의 상태 손잡이(세션 기록 프록시)를 보고, 읽기는 세션 값·쓰기는 넣을 때 재생.
  - (4단계) 월드 밖 `Mob#setNoAi` — 샌드박스에 하고 새 `EntityOp.GoalSetNoAi` 로 기록해 넣을 때 재생. 월드 밖 목표 추가 등은 기존 `NmsGoals` 샌드박스 길.
  - (4단계) `ServerGamePacketListenerImpl#resetPosition`(서버 `PlayerMoveValidator.resetPosition` 로 가는 다리 `playerResetPositionNow`), `Player.STANDING_DIMENSIONS`(바닐라 클래스 초기화 식 그대로 —
    `EntityDimensions` 몸통이 없는 빌드에서는 `Player` 초기화가 깨지지 않게 null). moonrise `EntityLookup.addNewEntity` 길은 `NmsEntityCreateTest` 가 이미 덮는다.
  - Spigot 이름 플러그인이라 매핑 파일이 필요(클라우드는 hub.spigotmc.org 403 — 로컬 시험은 Paper `reobf.tiny` 로 만들어 씀).
