package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Stream;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.server.plugin.NamedGoalFields;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/**
 * 필드 리다이렉트 {@code => goal} 줄(2026-12-16): 몹 목표 shim 의 바닐라 원시형 필드를 서버 목표의 같은 이름 필드로 잇는다.
 * 명세의 모든 {@code => goal} 줄이 서버 목표 필드로 풀리는지, 접근자가 월드 몹의 서버 목표 값을 읽고 쓰는지, final 필드는 읽기 전용인지 본다.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NmsGoalFieldTest {

    FurnaceTestServer server;
    ServerLevel level;
    BlockPos at;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        var tp = server.join("GoalFields");
        server.tick(3);
        var loc = tp.player().location();
        at = new BlockPos((int) Math.floor(loc.x()) + 3, (int) Math.floor(loc.y()), (int) Math.floor(loc.z()) + 3);
        level = ((CraftWorld) Bukkit.getWorlds().get(0)).getHandle();
    }

    @AfterAll
    void stop() { if (server != null) server.close(); }

    <T> T on(Supplier<T> task) { return server.onRegion(at, task); }

    /** 서버 목표 클래스를 바닐라 단순 이름으로 찾는다(entity.ai.goal 와 그 아래 패키지). */
    static Class<? extends org.domi.furnace.server.entity.ai.Goal> serverGoal(String simple) throws IOException {
        Path root = Path.of("..", "furnace-server", "src", "main", "java", "org", "domi", "furnace", "server", "entity", "ai", "goal");
        try (Stream<Path> files = Files.walk(root)) {
            for (Path p : files.filter(x -> x.getFileName().toString().equals(simple + ".java")).toList()) {
                String rel = root.relativize(p).toString().replace('/', '.').replace('\\', '.');
                try {
                    return Class.forName("org.domi.furnace.server.entity.ai.goal." + rel.substring(0, rel.length() - 5)).asSubclass(org.domi.furnace.server.entity.ai.Goal.class);
                } catch (ClassNotFoundException e) {
                    throw new IllegalStateException(e);
                }
            }
        }
        return null;
    }

    @Test
    void everyGoalLineResolvesToAServerGoalField() throws IOException {
        List<String> bad = new ArrayList<>();
        int n = 0;
        try (Stream<Path> specs = Files.list(Path.of(System.getProperty("furnace.vdiff.specDir", "src/shimspec")))) {
            for (Path p : specs.filter(x -> x.toString().endsWith(".spec")).toList()) {
                String cls = null;
                for (String l : Files.readAllLines(p)) {
                    String t = l.strip();
                    if (l.startsWith("class ")) {
                        String c = t.split("\\s+")[1];
                        cls = c.substring(c.lastIndexOf('.') + 1);
                        continue;
                    }
                    int a = t.indexOf("=> goal");
                    if (a < 0 || t.startsWith("#") || t.startsWith("=> goal-own", a)) continue;   // goal-own 은 아래 시험
                    String name = t.substring(0, a).strip();
                    if (name.indexOf(':') > 0) name = name.substring(0, name.indexOf(':'));
                    n++;
                    Class<? extends org.domi.furnace.server.entity.ai.Goal> sc = serverGoal(cls);
                    if (sc == null || !NamedGoalFields.resolvable(sc, cls + "#" + name)) {
                        bad.add(p.getFileName() + ": " + cls + "#" + name + " - no server goal field (server class " + sc + ")");
                    }
                }
            }
        }
        assertTrue(n > 100, "=> goal 줄 " + n);
        assertEquals(List.of(), bad);
    }

    /** {@code => goal-own} 줄: 주인 몹으로 답하는 이름({@code NmsGoals.OWNER_FIELDS})은 모두 명세에 있는 줄이다(이름이 어긋나면 보기가 null 대신 던진다). */
    @Test
    void ownerFieldNamesAreGoalOwnLines() throws IOException {
        java.util.Set<String> lines = new java.util.HashSet<>();
        String cls = null;
        for (String l : Files.readAllLines(Path.of(System.getProperty("furnace.vdiff.specDir", "src/shimspec")).resolve("mob-goals.spec"))) {
            String t = l.strip();
            if (l.startsWith("class ")) {
                String c = t.split("\\s+")[1];
                cls = c.substring(c.lastIndexOf('.') + 1);
            } else if (!t.startsWith("#") && t.contains("=> goal-own")) {
                lines.add(cls + "#" + t.substring(0, t.indexOf("=> goal-own")).strip().split(":")[0]);
            }
        }
        var gone = new java.util.TreeSet<>(NmsGoals.OWNER_FIELDS);
        gone.removeAll(lines);
        assertEquals(java.util.Set.of(), gone);
    }

    /** 서버 목표의 객체 값: 주인 몹은 그 shim, 빈 엔티티 칸은 null, 서버에 없는 이름은 알려 주고 던진다(빈 값으로 답하지 않는다). */
    @Test
    void objectFieldsOfAServerGoalAreReadThroughTheView() {
        Mob m = (Mob) EntityType.CHICKEN.create(level, EntitySpawnReason.COMMAND);
        m.moveTo(at.x() + 0.5, at.y(), at.z() + 0.5, 0.0F, 0.0F);
        assertTrue(on(() -> level.addFreshEntity(m, SpawnReason.CUSTOM)));
        try {
            Goal tempt = m.goalSelector.getAvailableGoals().stream().map(w -> w.getGoal()).filter(g -> g instanceof TemptGoal).findFirst().orElseThrow();
            assertEquals(m, on(() -> NmsGoals.boundField(tempt, "TemptGoal#mob")));
            assertEquals(null, on(() -> NmsGoals.boundField(tempt, "TemptGoal#player")));
            assertThrows(UnsupportedNmsCall.class, () -> on(() -> NmsGoals.boundField(tempt, "TemptGoal#noSuchField")));
        } finally {
            on(() -> { m.getBukkitEntity().remove(); return null; });
        }
    }

    /** 쥐고 있던 몹 객체는 서버 몹을 따라간다(주인 스레드): 자리·방향은 지금 값, 지우면 지워짐이고 자리는 마지막 값. */
    @Test
    void heldMobObjectFollowsTheServerMob() {
        Mob m = (Mob) EntityType.CHICKEN.create(level, EntitySpawnReason.COMMAND);
        m.moveTo(at.x() + 0.5, at.y(), at.z() + 0.5, 0.0F, 0.0F);
        assertTrue(on(() -> level.addFreshEntity(m, SpawnReason.CUSTOM)));
        on(() -> {
            var s = org.domi.furnace.api.internal.Internals.get().entityNow(m.getBukkitEntity().furnaceHandle(), org.domi.furnace.server.entity.Mob.class);
            s.setPos(at.x() + 1.25, at.y() + 0.5, at.z() + 0.75);
            assertEquals(at.x() + 1.25, m.getX());
            assertEquals(at.y() + 0.5, m.getY());
            assertEquals(at.z() + 0.75, m.position().z);
            m.getBukkitEntity().remove();
            assertTrue(m.isRemoved());
            assertEquals(at.x() + 1.25, m.getX());
            return null;
        });
    }

    @Test
    void accessorsReadAndWriteTheServerGoalOfAWorldMob() {
        Mob m = (Mob) EntityType.CHICKEN.create(level, EntitySpawnReason.COMMAND);
        m.moveTo(at.x() + 0.5, at.y(), at.z() + 0.5, 0.0F, 0.0F);
        assertTrue(on(() -> level.addFreshEntity(m, SpawnReason.CUSTOM)));
        try {
            Goal panic = m.goalSelector.getAvailableGoals().stream().map(w -> w.getGoal()).filter(g -> g instanceof PanicGoal).findFirst().orElseThrow();
            // 읽기: 서버 PanicGoal.speedModifier(final) = 닭의 1.4
            assertEquals(1.4, (Double) NmsGoalFields.named(panic, "PanicGoal#speedModifier"), 1e-9);
            // 쓰기: 월드 몹에서는 값만 바뀐다. 다시 읽으면 새 값이고 서버 필드에도 닿았다
            assertEquals(false, NmsGoalFields.named(panic, "PanicGoal#isRunning"));
            on(() -> { NmsGoalFields.setNamed(panic, "PanicGoal#isRunning", true); return null; });
            assertEquals(true, on(() -> NmsGoalFields.named(panic, "PanicGoal#isRunning")));
            on(() -> { NmsGoalFields.setNamed(panic, "PanicGoal#isRunning", false); return null; });
            // final 은 읽기 전용(서버가 거절), 모르는 키·잘못된 값 형식은 IllegalArgumentException
            assertThrows(IllegalArgumentException.class, () -> on(() -> { NmsGoalFields.setNamed(panic, "PanicGoal#speedModifier", 2.0); return null; }));
            assertThrows(IllegalArgumentException.class, () -> on(() -> NmsGoalFields.named(panic, "PanicGoal#noSuchField")));
            assertThrows(IllegalArgumentException.class, () -> on(() -> { NmsGoalFields.setNamed(panic, "PanicGoal#isRunning", 1); return null; }));
            // 다른 클래스의 키는 이 목표의 사슬에 없어 거절
            assertThrows(IllegalArgumentException.class, () -> on(() -> NmsGoalFields.named(panic, "TemptGoal#canScare")));
            Goal tempt = m.goalSelector.getAvailableGoals().stream().map(w -> w.getGoal()).filter(g -> g instanceof TemptGoal).findFirst().orElseThrow();
            assertEquals(false, on(() -> NmsGoalFields.named(tempt, "TemptGoal#canScare")));
        } finally {
            on(() -> { m.getBukkitEntity().remove(); return null; });
        }
    }
}
