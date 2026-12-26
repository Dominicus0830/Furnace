package org.domi.furnace.compat.shimgen.o3;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.level.dimension.end.DragonRespawnAnimation;
import net.minecraft.world.level.dimension.end.EndDragonFight;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.DragonBattle;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.domi.furnace.compat.nms.gen.FieldRedirects;
import org.domi.furnace.test.FurnaceTestServer;

/** 드래곤 전투·부위·위더 보스바(2026-12-22, docs/compat/dragon-wither-2026-12-22.md) — 전체 껍데기 쪽({@link DragonWitherShellTest}). */
public final class ShimDragonWitherProbe {
    private static World end;
    private static ServerLevel level;

    private ShimDragonWitherProbe() {}

    /** 엔드 한가운데(전투를 가진 region)에서. */
    private static <T> T on(Supplier<T> task) throws Exception {
        var fw = ((CraftWorld) end).furnaceHandle();
        fw.loadChunkAsync(0, 0, true).get(60, java.util.concurrent.TimeUnit.SECONDS);
        return fw.scheduler(new org.domi.furnace.api.world.BlockPos(0, 0, 0)).submit(task).get(60, java.util.concurrent.TimeUnit.SECONDS);
    }

    static void check(List<String> out, String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    private static RuntimeException rethrow(InvocationTargetException e) {
        return e.getCause() instanceof RuntimeException r ? r : new IllegalStateException(e.getCause());
    }

    /** 플러그인의 GETFIELD 가 바뀌어 부르는 접근자. */
    static Object get(Object self, String field) {
        try {
            for (Method m : FieldRedirects.class.getMethods()) {
                if (m.getName().equals("get$" + field) && m.getParameterCount() == 1) return m.invoke(null, self);
            }
            throw new IllegalStateException("no accessor get$" + field);
        } catch (InvocationTargetException e) {
            throw rethrow(e);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    static void set(Object self, String field, Object value) {
        try {
            for (Method m : FieldRedirects.class.getMethods()) {
                if (m.getName().equals("set$" + field) && m.getParameterCount() == 2) {
                    m.invoke(null, self, value);
                    return;
                }
            }
            throw new IllegalStateException("no accessor set$" + field);
        } catch (InvocationTargetException e) {
            throw rethrow(e);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    /** 같은 이름의 겹친 메서드(1.21.4 setCreakingInfo(UUID)·(Creaking))를 가르는 참조 인자 검사. */
    private static boolean accepts(Method m, Object[] args) {
        Class<?>[] types = m.getParameterTypes();
        for (int i = 0; i < args.length; i++) {
            if (args[i] != null && !types[i].isPrimitive() && !types[i].isInstance(args[i])) return false;
        }
        return true;
    }

    /** 이름·인자 수·참조 인자의 타입으로 찾은 메서드(하위 → 상위). */
    static Object call(Object self, String name, Object... args) {
        for (Class<?> c = self.getClass(); c != null; c = c.getSuperclass()) {
            for (Method m : c.getDeclaredMethods()) {
                if (!m.getName().equals(name) || m.getParameterCount() != args.length || m.isBridge() || !accepts(m, args)) continue;
                try {
                    m.setAccessible(true);
                    return m.invoke(self, args);
                } catch (InvocationTargetException e) {
                    throw rethrow(e);
                } catch (IllegalAccessException e) {
                    throw new IllegalStateException(e);
                }
            }
        }
        throw new IllegalStateException("no method " + name + " in " + self.getClass());
    }

    private static Entity make(EntityType<?> type, double y) {
        Entity m = type.create(level, EntitySpawnReason.COMMAND);
        m.moveTo(4.5, y, 4.5, 0.0F, 0.0F);
        return m;
    }

    static String thrown(Runnable r) {
        try {
            r.run();
            return "nothing";
        } catch (RuntimeException e) {
            return e.getClass().getSimpleName();
        }
    }

    public static List<String> run() throws Exception {
        List<String> out = new ArrayList<>();
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).multiWorld(true).start()) {
            Bukkit.setServer(CraftServer.INSTANCE);
            end = Bukkit.createWorld(new WorldCreator("fight").environment(World.Environment.THE_END));
            level = ((CraftWorld) end).getHandle();
            DragonBattle battle = null;
            for (int i = 0; i < 300 && battle == null; i++) {
                battle = on(end::getEnderDragonBattle);
                if (battle == null) Thread.sleep(100);
            }
            DragonBattle b = battle;
            on(() -> {
                fight(out, b);
                dragon(out);
                wither(out);
                return null;
            });
        }
        return out;
    }

    private static void fight(List<String> out, DragonBattle b) {
        EndDragonFight f = (EndDragonFight) call(level, "getDragonFight");
        check(out, "one fight object per level", true, f == call(level, "getDragonFight"));
        check(out, "no fight in the overworld", null, call(((CraftWorld) Bukkit.getWorlds().get(0)).getHandle(), "getDragonFight"));
        b.setPreviouslyKilled(true);
        check(out, "previouslyKilled follows the server", true, call(f, "hasPreviouslyKilledDragon"));
        set(f, "EndDragonFight$previouslyKilled", false);
        check(out, "previouslyKilled written", false, b.hasBeenPreviouslyKilled());
        // 보스바: Paper 전투 객체의 dragonEvent 가 서버 막대 하나다
        ServerBossEvent bar = (ServerBossEvent) field(f, "dragonEvent");
        call(bar, "setColor", BossEvent.BossBarColor.BLUE);
        check(out, "dragon bar colour", BarColor.BLUE, b.getBossBar().getColor());
        b.getBossBar().setProgress(0.25);
        check(out, "dragon bar progress", 0.25F, call(bar, "getProgress"));
        check(out, "dragon bar music", true, call(bar, "shouldPlayBossMusic"));
        // 관문 목록은 같은 객체를 나눠 쓴다
        @SuppressWarnings("unchecked") List<Integer> gateways = (List<Integer>) field(f, "gateways");
        int left = gateways.size();
        check(out, "gateways shared", 20 - left, b.getGatewayCount());
        gateways.remove(gateways.size() - 1);
        check(out, "gateway removed by the plugin", 20 - left + 1, b.getGatewayCount());
        BlockPos portal = new BlockPos(0, 60, 0);
        set(f, "EndDragonFight$portalLocation", portal);
        check(out, "portalLocation", 60.0, b.getEndPortalLocation().getY());
        check(out, "portalLocation read", portal, get(f, "EndDragonFight$portalLocation"));
        check(out, "no respawn stage", null, get(f, "EndDragonFight$respawnStage"));
        set(f, "EndDragonFight$respawnStage", DragonRespawnAnimation.START);
        check(out, "respawnStage written", DragonBattle.RespawnPhase.START, b.getRespawnPhase());
        call(f, "setRespawnStage", DragonRespawnAnimation.SUMMONING_PILLARS);
        check(out, "setRespawnStage", DragonBattle.RespawnPhase.SUMMONING_PILLARS, b.getRespawnPhase());
        set(f, "EndDragonFight$respawnStage", null);
        set(f, "EndDragonFight$portalLocation", null);
        EnderDragon made = (EnderDragon) call(f, "createNewDragon");
        check(out, "createNewDragon", made.getUUID(), call(f, "getDragonUUID"));
        check(out, "the new dragon knows its fight", true, f == call(made, "getDragonFight"));
        check(out, "battle dragon", made.getUUID(), b.getEnderDragon().getUniqueId());
        call(made, "setDragonFight", new Object[] {null});
        check(out, "fight unset", null, call(made, "getDragonFight"));
        call(made, "setDragonFight", f);
        // 저장 꼴은 Paper 몸통이 묶인 값으로 만든다
        Object data = call(f, "saveData");
        check(out, "saved dragon", java.util.Optional.of(made.getUUID()), call(data, "dragonUUID"));
        // 플러그인이 만든 전투: 자기 필드로 돌고, 레벨·드래곤에는 달 수 없다
        EndDragonFight own = new EndDragonFight(level, 1L, EndDragonFight.Data.DEFAULT, BlockPos.ZERO);
        set(own, "EndDragonFight$previouslyKilled", true);
        check(out, "own fight field", true, call(own, "hasPreviouslyKilledDragon"));
        check(out, "own fight is separate", false, b.hasBeenPreviouslyKilled());
        check(out, "own fight on the level", "UnsupportedNmsCall", thrown(() -> call(level, "setDragonFight", own)));
        check(out, "own fight on a dragon", "UnsupportedNmsCall", thrown(() -> call(made, "setDragonFight", own)));
        made.discard();
        set(f, "EndDragonFight$dragonUUID", null);
        check(out, "dragonUUID cleared", null, b.getEnderDragon());
    }

    private static void dragon(List<String> out) {
        EnderDragon d = (EnderDragon) make(EntityType.ENDER_DRAGON, 100.0);
        check(out, "a dragon outside the world has no fight", null, call(d, "getDragonFight"));
        var before = (net.minecraft.world.entity.boss.enderdragon.DragonFlightHistory) get(d, "EnderDragon$flightHistory");
        before.record(42.0, 10.0F);
        level.addFreshEntity(d, SpawnReason.CUSTOM);
        check(out, "history written before spawning", 42.0, before.get(5).y());
        check(out, "history is one object", true, before == get(d, "EnderDragon$flightHistory"));
        before.record(7.0, 30.0F);
        check(out, "newest sample", "7.0 30.0", before.get(0).y() + " " + before.get(0).yRot());
        var between = (net.minecraft.world.entity.boss.enderdragon.DragonFlightHistory.Sample) call(before, "get", 0, 0.5F);
        check(out, "between two samples", "24.5 20.0", between.y() + " " + between.yRot());
        EnderDragonPart head = (EnderDragonPart) get(d, "EnderDragon$head");
        check(out, "head", true, head == d.getSubEntities()[0] && head.name.equals("head"));
        check(out, "wing2", true, get(d, "EnderDragon$wing2") == d.getSubEntities()[7]);
        check(out, "a part is its dragon", true, call(head, "is", d));
        int node = (Integer) call(d, "findClosestNode");
        check(out, "closest node", true, node >= 0 && node < 24);
        Object path = call(d, "findPath", node, (node + 6) % 12 + 12, null);
        check(out, "node path", true, path != null && (Integer) call(path, "getNodeCount") > 1);
        check(out, "experience", 500, call(d, "getExpReward", d.level(), null));
        d.discard();
    }

    private static void wither(List<String> out) {
        WitherBoss w = (WitherBoss) make(EntityType.WITHER, 110.0);
        call(w, "makeInvulnerable");   // 소환 제단이 월드에 넣기 전에 부른다
        ServerBossEvent bar = (ServerBossEvent) get(w, "WitherBoss$bossEvent");
        check(out, "own bar progress", 0.0F, call(bar, "getProgress"));
        check(out, "own bar colour", BossEvent.BossBarColor.PURPLE, call(bar, "getColor"));
        call(bar, "setName", Component.literal("Boss"));
        call(bar, "setOverlay", BossEvent.BossBarOverlay.NOTCHED_10);
        ((float[]) get(w, "WitherBoss$yRotHeads"))[1] = 33.0F;
        level.addFreshEntity(w, SpawnReason.CUSTOM);
        var live = ((org.bukkit.entity.Wither) w.getBukkitEntity()).getBossBar();
        check(out, "bar moved into the world: name", "Boss", live.getTitle());
        check(out, "bar moved into the world: overlay", org.bukkit.boss.BarStyle.SEGMENTED_10, live.getStyle());
        check(out, "bar moved into the world: progress", 0.0, live.getProgress());
        check(out, "bar stays purple", BarColor.PURPLE, live.getColor());
        check(out, "same bar object", true, bar == get(w, "WitherBoss$bossEvent"));
        call(bar, "setProgress", 0.5F);
        check(out, "bar write", 0.5, live.getProgress());
        check(out, "darkens", true, call(bar, "shouldDarkenScreen"));
        check(out, "invulnerable ticks", 220, call(w, "getInvulnerableTicks"));
        check(out, "head angle", 33.0F, ((float[]) call(w, "getHeadYRots"))[1]);
        w.discard();
    }

    private static Object field(Object self, String name) {
        try {
            var f = self.getClass().getDeclaredField(name);
            f.setAccessible(true);
            return f.get(self);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
