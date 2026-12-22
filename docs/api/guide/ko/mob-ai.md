+++
title = "몹 AI"
description = "몹 목표 추가·제거, 바닐라 목표 재사용, 길찾기 비용과 훅, 브레인 몹의 기억·활동·행동·센서."
+++

플러그인으로 몹의 행동을 바꿀 수 있습니다. 아무것도 추가하지 않으면 몹은 바닐라와 똑같이 움직입니다. 목표·기억·경로 종류는 모두 이름(`minecraft:melee_attack`, `minecraft:home`)으로 다루므로 서버 내부 클래스를 알 필요가 없습니다.

## AI 핸들 얻기

| 방법 | 사용하는 경우 |
|---|---|
| `mob.editAi(ai -> …)` | 아무 스레드에서나 호출할 수 있습니다. 해당 몹을 소유한 region 스레드로 넘어가 실행되며, 몹이 다른 region 으로 이동해도 따라갑니다 |
| `mob.aiNow()` | 이미 해당 몹을 소유한 스레드에서 실행 중일 때 사용합니다. 예를 들어 스폰 이벤트 핸들러 안에서 첫 틱 전에 AI 를 바꾸는 경우입니다 |

`MobAi` 는 해당 스레드에서만 사용할 수 있는 핸들입니다. 다른 스레드에서 호출하면 `ThreadOwnershipException` 이 발생합니다.

## 목표

몹의 목표는 행동 목표(`GoalSet.GOALS`)와 대상 목표(`GoalSet.TARGETS`) 두 묶음으로 나뉩니다. 우선순위(숫자가 작을수록 먼저 실행)와 제어 항목(`MOVE`·`LOOK`·`JUMP`·`TARGET`)의 규칙은 바닐라와 같습니다.

```java
import java.util.Set;
import org.domi.furnace.api.entity.Mob;
import org.domi.furnace.api.entity.ai.GoalControl;
import org.domi.furnace.api.entity.ai.GoalKey;
import org.domi.furnace.api.entity.ai.GoalSet;
import org.domi.furnace.api.entity.ai.MobAi;
import org.domi.furnace.api.entity.ai.MobGoal;
import org.domi.furnace.api.entity.ai.VanillaGoal;
import org.domi.furnace.api.plugin.FurnacePlugin;

public final class GuardPlugin extends FurnacePlugin {

    /** 정해 둔 자리에서 멀어지면 그 자리로 돌아가는 목표. 모든 메서드는 몹의 region 스레드에서 불린다. */
    static final class ReturnHome implements MobGoal {
        private final double x, y, z;

        ReturnHome(double x, double y, double z) { this.x = x; this.y = y; this.z = z; }

        @Override public GoalKey key() { return GoalKey.of("guard", "return_home"); }
        @Override public Set<GoalControl> controls() { return Set.of(GoalControl.MOVE); }

        @Override
        public boolean shouldActivate(MobAi mob) {
            var at = mob.location();
            double dx = at.x() - x, dz = at.z() - z;
            return dx * dx + dz * dz > 16 * 16;
        }

        @Override public void start(MobAi mob) { mob.moveTo(x, y, z, 1.0); }
        @Override public boolean shouldStayActive(MobAi mob) { return mob.isMoving(); }
    }

    void makeGuard(Mob zombie) {
        var home = zombie.location();
        zombie.editAi(ai -> {
            ai.removeGoals(GoalSet.GOALS, GoalKey.minecraft("random_stroll"));      // 바닐라 목표도 이름으로 뺀다
            ai.addGoal(this, GoalSet.GOALS, 1, new ReturnHome(home.x(), home.y(), home.z()));
            ai.addGoal(GoalSet.TARGETS, 2, VanillaGoal.nearestAttackableTarget("minecraft:cow", true));
            return null;
        });
    }
}
```

- `VanillaGoal` 로 바닐라 목표를 그대로 가져다 쓸 수 있습니다.
  - 행동 목표: `meleeAttack`·`randomStroll`·`waterAvoidingRandomStroll`·`randomSwimming`·`lookAtPlayer`·`randomLookAround`·`panic`·`tempt`·`avoidEntity`·`leapAtTarget`·`moveTowardsTarget`·`openDoor`·`fleeSun`·`breathAir`·`breed`·`followParent`·`floatInWater`
  - 대상 목표: `nearestAttackableTarget`·`hurtByTarget` 등
  - 해당 몹 종류에 맞지 않는 목표(동물이 아닌 몹에 번식 목표 등)는 추가할 때 거부됩니다.
- `goals(set)`·`runningGoals(set)` 로 현재 등록된 목표와 실행 중인 목표를 확인합니다.
- 바닐라 목표의 이름은 클래스 이름에서 `Goal` 을 뺀 snake_case 이며, Paper 의 `VanillaGoal` 키와 같은 방식입니다.
- 목표 안에서 다른 목표를 추가하거나 제거할 수 있습니다. 실행 중인 목표를 제거하면 먼저 중지됩니다.
- 플러그인이 비활성화되면 그 플러그인의 목표는 자동으로 제거됩니다.
- 플러그인 목표는 저장되지 않으므로, 청크가 다시 로드된 몹에는 목표를 다시 추가해야 합니다(Paper 와 같습니다).

## 움직임과 대상

- 움직임: `moveTo(x, y, z, speed)`·`moveTo(uuid, speed)`·`stopMoving()`·`isMoving()`·`lookAt(x, y, z)`·`jump()`
- 대상: `target()`·`setTarget(uuid)`

대상을 바꾸면 `EntityTargetEvent` 가 호출됩니다. `setNoAi(true)` 는 AI 전체를 끕니다.

## 길찾기

```java
import org.domi.furnace.api.entity.Mob;
import org.domi.furnace.api.entity.ai.PathNodeType;
import org.domi.furnace.api.plugin.FurnacePlugin;

public final class KeepOut extends FurnacePlugin {

    void fence(Mob mob) {
        mob.editAi(ai -> {
            ai.setPathCost(PathNodeType.WATER, -1);                 // 물로는 가지 않는다
            // x < 0 인 위치는 막힌 곳으로 본다. null 은 바닐라 판정 그대로
            ai.setPathTypeHook(this, (x, y, z, vanilla) -> x < 0 ? PathNodeType.BLOCKED : null);
            return null;
        });
    }
}
```

- `setPathCost(type, cost)` 는 경로 노드 종류별 비용(바닐라의 `setPathfindingMalus`)을 정합니다. 음수이면 해당 종류의 블록으로는 이동하지 않습니다.
- 경로 종류 훅은 바닐라가 판정한 노드 종류를 받아서, 바꿀 종류를 반환합니다. 걷기·비행·수영·수륙양용 길찾기에 모두 적용됩니다.
- 훅은 길찾기 도중 아주 자주 호출되므로 가볍게 작성하세요. 예외가 발생하면 바닐라 값을 사용하고 훅을 제거합니다.

## 브레인 몹

주민·피글린·아홀로틀·워든·염소·개구리 같은 몹은 목표 대신 **브레인**(기억·센서·활동·행동)으로 움직입니다. `ai.brain()` 으로 브레인 핸들을 얻을 수 있습니다.

```java
import org.domi.furnace.api.entity.Mob;
import org.domi.furnace.api.entity.ai.MobAi;
import org.domi.furnace.api.entity.ai.brain.ActivityKey;
import org.domi.furnace.api.entity.ai.brain.BrainBehavior;
import org.domi.furnace.api.entity.ai.brain.GlobalBlockPos;
import org.domi.furnace.api.entity.ai.brain.MemoryKey;
import org.domi.furnace.api.entity.ai.brain.MobBrain;
import org.domi.furnace.api.plugin.FurnacePlugin;

public final class VillageGuard extends FurnacePlugin {

    static final ActivityKey GUARD = ActivityKey.of("village", "guard");

    void assign(Mob villager) {
        villager.editAi(ai -> {
            ai.brain().ifPresent(brain -> {
                brain.setMemory(MemoryKey.HOME, GlobalBlockPos.of("minecraft:overworld", 10, 64, -3));
                brain.addBehavior(this, GUARD, 0, new BrainBehavior() {
                    @Override public void tick(MobAi mob, MobBrain b) { mob.lookAt(10, 65, -3); }
                });
                brain.forceActivity(GUARD);          // 놓을 때까지 이 활동에 머문다
            });
            return null;
        });
    }
}
```

| 영역 | 메서드와 설명 |
|---|---|
| 기억 | `memory(key)`·`setMemory(key, value[, ttl])`·`eraseMemory(key)`·`registerMemory(key)`. 바닐라 기억은 `MemoryKey.HOME` 같은 상수로, 플러그인이 직접 정의하는 기억은 `MemoryKey.plugin(…)`(저장되지 않음)으로 지정합니다 |
| 활동 | `trySetActivity(a)`(바닐라 조건을 지킴)·`forceActivity(a)`(해제할 때까지 고정)·`releaseActivity()`·`activeActivities()` |
| 행동 | `addBehavior(plugin, activity, priority, behavior)`·`removeBehavior`·`behaviors()` |
| 센서 | `addSensor(plugin, sensor)`: 지정한 틱마다 주변을 살펴 기억을 채웁니다. 바닐라 센서 다음에 실행됩니다 |

기억에 저장할 수 있는 값의 형식은 다음과 같습니다.

- 엔티티: UUID
- 위치: `BlockPos`·`GlobalBlockPos`
- 이동 목적지: `WalkTarget`

저장 형식은 바뀌지 않으므로, 플러그인을 제거해도 월드는 바닐라에서 그대로 열립니다.

## 읽기 결과 형식

`MobPath` 는 `MobState.findPath`·`currentPath` 가 주는 길로, 그 몹을 가진 region 스레드에서만 읽습니다. 걸린 목표 하나의 모습은 `GoalInfo`, 브레인의 행동·기억은 `BehaviorInfo`·`MemoryInfo` 입니다. 플러그인 행동이 시작 조건을 정할 때는 `MemoryCondition` 을, 바라보거나 걸어갈 대상은 `BrainTarget`(엔티티 또는 블록)을 사용합니다. 기억 값의 모양은 `MemoryValueType`, 센서 이름은 `SensorKey` 입니다.

## 관련 레퍼런스

- [엔티티](ref:entity) — `Mob`·`MobAi`·`MobGoal`·`VanillaGoal`·`PathNodeType`·`PathTypeHook`·`MobBrain`·`MemoryKey`·`ActivityKey`·`BrainBehavior`·`BrainSensor`
