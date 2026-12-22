// 행동 표를 배열로 편 뒤에도 도는 순서가 같은지: 우선순위 → 활동 → 넣은 순서로 표를 그대로 도는 모델과 견준다.
// 행동을 넣고 빼기, 틱 도중 활동이 바뀌는 경우(그 뒤 묶음부터 새 활동으로 판정)를 무작위로 섞는다.
package org.domi.furnace.server.entity.ai.brain;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.entity.Mob;
import org.domi.furnace.server.entity.ai.behavior.BehaviorControl;
import org.junit.jupiter.api.Test;

class BrainBehaviorTableTest {

    private static final Activity[] ACTIVITIES = {Activity.CORE, Activity.IDLE, Activity.WORK, Activity.PLAY, Activity.REST, Activity.PANIC};

    /** 번호로 정해지는 행동: switchTo 가 있으면 시작을 물을 때 활동을 바꾸고, runs 면 켜져서 틱 두 번째에 멈춘다. */
    private static final class Probe implements BehaviorControl<Mob> {
        final int id;
        final Activity switchTo;
        final boolean runs;
        final List<String> log;
        Brain<Mob> brain;
        Status status = Status.STOPPED;
        int ticks;

        Probe(int id, Activity switchTo, boolean runs, List<String> log) {
            this.id = id;
            this.switchTo = switchTo;
            this.runs = runs;
            this.log = log;
        }

        @Override public Status getStatus() { return status; }

        @Override
        public boolean tryStart(ChunkLevel level, Mob entity, long gameTime) {
            log.add("start " + id);
            if (switchTo != null) brain.setActiveActivityIfPossible(switchTo);
            if (runs) {
                status = Status.RUNNING;
                ticks = 0;
            }
            return runs;
        }

        @Override
        public void tickOrStop(ChunkLevel level, Mob entity, long gameTime) {
            log.add("tick " + id);
            if (++ticks >= 2) status = Status.STOPPED;
        }

        @Override public void doStop(ChunkLevel level, Mob entity, long gameTime) { status = Status.STOPPED; }

        @Override public String debugString() { return "probe" + id; }
    }

    /** 표를 그대로 도는 모델. */
    private static final class Model {
        final Map<Integer, Map<Activity, Set<Integer>>> table = new TreeMap<>();
        final Map<Integer, Probe> probes = new HashMap<>();
        final Map<Integer, Integer> running = new HashMap<>();
        final Set<Activity> active = new HashSet<>(Set.of(Activity.CORE, Activity.IDLE));
        final List<String> log = new ArrayList<>();

        void add(int priority, Activity a, Probe p) {
            table.computeIfAbsent(priority, k -> new HashMap<>()).computeIfAbsent(a, k -> new LinkedHashSet<>()).add(p.id);
            probes.put(p.id, p);
        }

        void remove(int id) {
            for (var m : table.values()) {
                for (var s : m.values()) s.remove(id);
                m.values().removeIf(Set::isEmpty);   // 빈 묶음도 뺀다 — 다시 넣을 때 해시 표 안 자리가 달라질 수 있다
            }
            running.remove(id);
        }

        void tick() {
            for (var m : table.values()) for (var e : m.entrySet()) {
                if (!active.contains(e.getKey())) continue;
                for (int id : e.getValue()) {
                    if (running.containsKey(id)) continue;
                    log.add("start " + id);
                    Probe p = probes.get(id);
                    if (p.switchTo != null && !active.contains(p.switchTo)) {
                        active.clear();
                        active.add(Activity.CORE);
                        active.add(p.switchTo);
                    }
                    if (p.runs) running.put(id, 0);
                }
            }
            for (var m : table.values()) for (var s : m.values()) for (int id : s) {
                Integer t = running.get(id);
                if (t == null) continue;
                log.add("tick " + id);
                if (t + 1 >= 2) running.remove(id);
                else running.put(id, t + 1);
            }
        }
    }

    @Test
    void flatTableRunsInTableOrder() {
        var level = new BlockPlacementTest.TestLevel();
        int switched = 0, started = 0;
        for (int seed = 0; seed < 60; seed++) {
            Random r = new Random(seed);
            List<String> log = new ArrayList<>();
            Brain<Mob> brain = new Brain<>(List.of(), List.of());
            Model model = new Model();
            brain.setCoreActivities(Set.of(Activity.CORE));
            for (Activity a : ACTIVITIES) brain.addActivity(a, List.of());
            brain.setDefaultActivity(Activity.IDLE);
            brain.useDefaultActivity();
            int next = 0;
            for (int t = 0; t < 40; t++) {
                for (int k = t == 0 ? 12 : r.nextInt(3); k > 0; k--) {
                    Probe p = new Probe(next++, r.nextInt(6) == 0 ? ACTIVITIES[1 + r.nextInt(5)] : null, r.nextInt(3) == 0, log);
                    p.brain = brain;
                    int priority = r.nextInt(8);
                    Activity a = ACTIVITIES[r.nextInt(ACTIVITIES.length)];
                    brain.addActivity(a, List.of(Map.entry(priority, p)));
                    model.add(priority, a, p);
                }
                if (r.nextInt(3) == 0) {
                    int gone = r.nextInt(next);
                    brain.removeBehaviors((a, b) -> b instanceof Probe p && p.id == gone, level, null);
                    model.remove(gone);
                }
                Set<Activity> before = Set.copyOf(model.active);
                brain.tick(level, null);
                model.tick();
                if (!before.equals(model.active)) switched++;
                assertEquals(model.log, log, "seed=" + seed + " tick=" + t);
                assertEquals(model.active, brain.getActiveActivities(), "seed=" + seed + " tick=" + t);
                assertEquals(model.running.keySet().size(), brain.getRunningBehaviors().size(), "seed=" + seed + " tick=" + t);
            }
            started += log.size();
        }
        assertTrue(switched > 100 && started > 10_000, "틱 도중 활동이 바뀌는 경우를 충분히 지난다: " + switched + ", " + started);
    }

    @Test
    void memoriesKeepRegistrationOrderAndIgnoreUnregistered() {
        Brain<Mob> brain = new Brain<>(List.of(MemoryModuleType.WALK_TARGET, MemoryModuleType.HOME, MemoryModuleType.ATTACK_COOLING_DOWN), List.of());
        assertEquals(List.of(MemoryModuleType.WALK_TARGET, MemoryModuleType.HOME, MemoryModuleType.ATTACK_COOLING_DOWN), List.copyOf(brain.memoryEntries().keySet()));
        brain.setMemory(MemoryModuleType.LAST_WOKEN, 5L);
        assertFalse(brain.isMemoryRegistered(MemoryModuleType.LAST_WOKEN));
        assertFalse(brain.checkMemory(MemoryModuleType.LAST_WOKEN, MemoryStatus.REGISTERED));
        assertThrows(IllegalStateException.class, () -> brain.getMemory(MemoryModuleType.LAST_WOKEN));
        assertNull(brain.getMemoryInternal(MemoryModuleType.LAST_WOKEN));
        brain.registerMemory(MemoryModuleType.LAST_WOKEN);
        brain.setMemory(MemoryModuleType.LAST_WOKEN, 5L);
        brain.registerMemory(MemoryModuleType.LAST_WOKEN);   // 다시 등록해도 값은 그대로
        assertEquals(5L, brain.getMemory(MemoryModuleType.LAST_WOKEN).orElseThrow());
        brain.setMemoryWithExpiry(MemoryModuleType.ATTACK_COOLING_DOWN, true, 1L);
        brain.tick(new BlockPlacementTest.TestLevel(), null);
        assertTrue(brain.hasMemoryValue(MemoryModuleType.ATTACK_COOLING_DOWN));
        brain.tick(new BlockPlacementTest.TestLevel(), null);
        assertFalse(brain.hasMemoryValue(MemoryModuleType.ATTACK_COOLING_DOWN), "남은 틱이 다하면 지운다");
    }
}
