package org.domi.furnace.compat.shimgen.o3;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.bukkit.Bukkit;
import org.bukkit.Difficulty;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.TrialSpawner;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * 시련 스포너 묶인 보기(2026-12-20 1단계) — 전체 껍데기 쪽. {@link TrialSpawnerShellTest} 가 전체 껍데기 로더에 올려 부른다.
 * NMS TrialSpawnerBlockEntity 의 trialSpawner 보기가 서버 시련 스포너의 요구 거리·쿨다운·불길함·평화 규칙 무시를 읽고 쓰는지 본다.
 */
public final class ShimTrialSpawnerProbe {
    private ShimTrialSpawnerProbe() {}

    static void check(List<String> out, String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    /** 얇은 껍데기로 컴파일하므로 Paper 몸통 메서드는 이름·인자 수로 찾아 부른다(정적이면 self 는 클래스). */
    static Object call(Object self, String name, Object... args) throws Exception {
        boolean isStatic = self instanceof Class<?>;
        for (Class<?> c = isStatic ? (Class<?>) self : self.getClass(); c != null; c = c.getSuperclass()) {
            for (java.lang.reflect.Method m : c.getDeclaredMethods()) {
                if (!m.getName().equals(name) || m.getParameterCount() != args.length || m.isSynthetic() || m.isBridge()) continue;
                m.setAccessible(true);
                try {
                    return m.invoke(isStatic ? null : self, args);
                } catch (java.lang.reflect.InvocationTargetException e) {
                    throw e.getCause() instanceof Exception x ? x : new RuntimeException(e.getCause());
                }
            }
        }
        throw new NoSuchMethodException(self + "#" + name + "/" + args.length);
    }

    public static List<String> run() throws Exception {
        FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        List<String> out = new ArrayList<>();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            World w = Bukkit.getWorlds().get(0);
            server.loadChunk(0, 0);
            server.onRegion(new org.domi.furnace.api.world.BlockPos(3, 120, 3), () -> {
                try {
                    inRegion(out, w);
                } catch (Exception e) {
                    out.add("threw " + e);
                }
                return null;
            });
            server.tick(1);
        } finally {
            server.close();
        }
        return out;
    }

    /** 그 칸의 region 스레드에서. */
    static void inRegion(List<String> out, World w) throws Exception {
        org.bukkit.block.Block b = w.getBlockAt(3, 120, 3);
        b.setType(Material.TRIAL_SPAWNER);
        TrialSpawner ts = (TrialSpawner) b.getState();
        ts.setRequiredPlayerRange(9);
        ts.setCooldownLength(1234);
        ts.setOminous(true);
        ts.getNormalConfiguration().setBaseSpawnsBeforeCooldown(9.5f);
        ts.getNormalConfiguration().setDelay(77);
        ts.update(true);

        ServerLevel level = ((CraftWorld) w).getHandle();
        BlockPos pos = new BlockPos(3, 120, 3);
        Object be = level.getBlockEntity(pos);
        Object spawner = call(be, "getTrialSpawner");
        check(out, "same view", true, spawner == call(be, "getTrialSpawner"));
        check(out, "required player range", 9, call(spawner, "getRequiredPlayerRange"));
        check(out, "target cooldown length", 1234, call(spawner, "getTargetCooldownLength"));
        // 서버는 틱에서 블록 상태로 불길함을 맞춘다 — 아직 틱 전이라 거짓
        check(out, "not ominous before tick", false, call(spawner, "isOminous"));

        // 평화로움에서는 못 뽑다가, 평화 규칙 무시를 켜면 뽑는다(서버 필드)
        w.setDifficulty(Difficulty.PEACEFUL);
        check(out, "peaceful blocks spawning", false, call(spawner, "canSpawnInLevel", level));
        call(spawner, "overridePeacefulAndMobSpawnRule");
        check(out, "override allows spawning", true, call(spawner, "canSpawnInLevel", level));

        // 2단계 설정: 서버 설정이 Paper 레코드로, 같은 값이면 같은 객체
        Object normal = call(spawner, "getNormalConfig");
        check(out, "same config object", true, normal == call(spawner, "getNormalConfig"));
        check(out, "config total mobs", 9.5f, call(normal, "totalMobs"));
        check(out, "config ticks between spawn", 77, call(normal, "ticksBetweenSpawn"));
        check(out, "config spawn range default", 4, call(normal, "spawnRange"));
        Object ominous = call(spawner, "getOminousConfig");
        check(out, "ominous config default", 6.0f, call(ominous, "totalMobs"));
        check(out, "getConfig is normal", true, call(spawner, "getConfig") == normal);
        // 필드 대입(플러그인 PUTFIELD 가 가는 손잡이): 새 레코드가 서버에 실리고, 읽으면 그 객체
        Class<?> cfg = normal.getClass();
        java.lang.reflect.Constructor<?> ctor = cfg.getDeclaredConstructors()[0];
        Object changed = ctor.newInstance(7, 3f, 2f, 2f, 1f, 55, call(normal, "spawnPotentialsDefinition"), call(normal, "lootTablesToEject"),
                call(normal, "itemsToDropWhenOminous"));
        Object handle = call(Class.forName("org.domi.furnace.compat.nms.NmsBoundCalls"), "view", spawner);
        call(handle, "furnaceSetBoundField", "TrialSpawner#normalConfig", net.minecraft.core.Holder.direct(changed));   // 1.21.3 부터 등록된 설정이나 안에 적은 설정의 Holder
        check(out, "assigned config object", true, call(spawner, "getNormalConfig") == changed);
        TrialSpawner after = (TrialSpawner) b.getState();
        check(out, "bukkit sees spawn range", 7, after.getNormalConfiguration().getSpawnRange());
        check(out, "bukkit sees delay", 55, after.getNormalConfiguration().getDelay());

        // 3단계 데이터: 늘 같은 보기, 값은 서버 데이터(저장 꼴로 확인)
        Object data = call(spawner, "getData");
        check(out, "same data view", true, data == call(spawner, "getData"));
        Object dataHandle = call(Class.forName("org.domi.furnace.compat.nms.NmsBoundCalls"), "view", data);
        @SuppressWarnings("unchecked") java.util.Set<java.util.UUID> detected =
                (java.util.Set<java.util.UUID>) call(dataHandle, "furnaceBoundField", "TrialSpawnerData#detectedPlayers");
        java.util.UUID u1 = new java.util.UUID(1, 2), u2 = new java.util.UUID(3, 4);
        check(out, "add player", true, detected.add(u1));
        check(out, "add again", false, detected.add(u1));
        detected.add(u2);
        check(out, "set size", 2, detected.size());
        call(dataHandle, "furnaceSetBoundField", "TrialSpawnerData#totalMobsSpawned", 5);
        call(dataHandle, "furnaceSetBoundField", "TrialSpawnerData#cooldownEndsAt", 12345L);
        net.minecraft.nbt.CompoundTag saved = (net.minecraft.nbt.CompoundTag) call(be, "saveWithoutMetadata", level.registryAccess());
        check(out, "saved players", 2, saved.getListOrEmpty("registered_players").size());
        check(out, "saved total mobs", 5, saved.getInt("total_mobs_spawned"));
        check(out, "saved cooldown", 12345L, saved.getLong("cooldown_ends_at"));
        for (java.util.Iterator<java.util.UUID> it = detected.iterator(); it.hasNext(); ) if (it.next().equals(u1)) it.remove();
        check(out, "iterator remove", java.util.Set.of(u2), new java.util.HashSet<>(detected));
        // Paper 몸통이 묶인 필드로 돈다: 다 죽은 현재 몹(없음)·쿨다운 끝 시각
        check(out, "all current mobs died", true, call(data, "haveAllCurrentMobsDied"));
        // Paper setEntityId 가 고친 값이 서버에 닿는다(쓰기 통과)
        call(be, "setEntityId", net.minecraft.world.entity.EntityType.ZOMBIE, net.minecraft.util.RandomSource.create(1));
        net.minecraft.nbt.CompoundTag after2 = (net.minecraft.nbt.CompoundTag) call(be, "saveWithoutMetadata", level.registryAccess());
        // 1.21.4: setEntityId 는 다음 스폰 데이터가 아니라 두 설정의 spawn_potentials 를 바꾼다(TrialSpawner#overrideEntityToSpawn)
        String overridden = after2.getCompoundOrEmpty("normal_config").getListOrEmpty("spawn_potentials").getCompoundOrEmpty(0).getCompoundOrEmpty("data").getCompoundOrEmpty("entity").getStringOr("id", "");
        check(out, "spawn data entity id " + (overridden.isEmpty() ? after2.toString() : ""), "minecraft:zombie", overridden);
        Object next = call(dataHandle, "furnaceBoundField", "TrialSpawnerData#nextSpawnData");
        check(out, "same next spawn data", true, next == call(dataHandle, "furnaceBoundField", "TrialSpawnerData#nextSpawnData"));
        // 4단계: 상태 접근은 블록 엔티티, 감지는 Paper 상수
        check(out, "state accessor is the block entity", true, call(spawner, "getState") == call(be, "getState"));
        Class<?> det = Class.forName("net.minecraft.world.level.block.entity.trialspawner.PlayerDetector");
        check(out, "player detector", det.getField("NO_CREATIVE_PLAYERS").get(null), call(spawner, "getPlayerDetector"));
        call(spawner, "setPlayerDetector", det.getField("INCLUDING_CREATIVE_PLAYERS").get(null));
        check(out, "player detector set", det.getField("INCLUDING_CREATIVE_PLAYERS").get(null), call(spawner, "getPlayerDetector"));
        try {
            call(spawner, "setPlayerDetector", det.getField("SHEEP").get(null));
            out.add("SHEEP detector should be unsupported");
        } catch (org.domi.furnace.compat.nms.UnsupportedNmsCall expected) {
            // 서버에 양 감지가 없다
        }

        // NMS removeOminous: 블록 상태를 끄고 서버 필드도 끈다
        call(spawner, "removeOminous", level, pos);
        check(out, "bukkit sees ominous off", false, ((TrialSpawner) b.getState()).isOminous());
        check(out, "nms ominous off", false, call(spawner, "isOminous"));
    }
}
