package org.domi.furnace.compat.shimgen.o3;

import static org.domi.furnace.compat.shimgen.o3.ShimDragonWitherProbe.call;
import static org.domi.furnace.compat.shimgen.o3.ShimDragonWitherProbe.check;
import static org.domi.furnace.compat.shimgen.o3.ShimDragonWitherProbe.get;
import static org.domi.furnace.compat.shimgen.o3.ShimDragonWitherProbe.set;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.domi.furnace.test.FurnaceTestServer;

/** 게임 규칙 묶음·스폰 지점·날갯짓·앵무새 소리 표·새끼 좀비(2026-12-22) — 전체 껍데기 쪽({@link EntityLevelValuesShellTest}). */
public final class ShimEntityLevelValuesProbe {
    private static CraftWorld world;
    private static ServerLevel level;

    private ShimEntityLevelValuesProbe() {}

    private interface Part {
        void run() throws Exception;
    }

    private static void part(List<String> out, String name, Part p) {
        try {
            p.run();
        } catch (Throwable t) {
            Throwable c = t;
            while (c.getCause() != null) c = c.getCause();
            out.add(name + ": " + c + " at " + (c.getStackTrace().length > 0 ? List.of(c.getStackTrace()).subList(0, Math.min(6, c.getStackTrace().length)) : "?"));
        }
    }

    public static List<String> run() throws Exception {
        List<String> out = new ArrayList<>();
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).start()) {
            Bukkit.setServer(CraftServer.INSTANCE);
            world = (CraftWorld) Bukkit.getWorlds().get(0);
            level = world.getHandle();
            part(out, "spawn", () -> spawnPoint(out));
            part(out, "tables", () -> tables(out));
            var fw = world.furnaceHandle();
            fw.loadChunkAsync(0, 0, true).get(60, TimeUnit.SECONDS);
            fw.scheduler(new org.domi.furnace.api.world.BlockPos(0, 100, 0)).submit(() -> {
                part(out, "mobs", () -> mobs(out));
                return null;
            }).get(60, TimeUnit.SECONDS);
        }
        return out;
    }

    private static Object constant(Class<?> c, String field) throws Exception {
        var f = c.getDeclaredField(field);
        f.setAccessible(true);
        return f.get(null);
    }

    private static void spawnPoint(List<String> out) {
        level.setDefaultSpawnPos(new BlockPos(20, 70, -30), 45.0F);
        check(out, "spawn", new BlockPos(20, 70, -30), level.getSharedSpawnPos());
        check(out, "angle", 45.0F, call(level, "getSharedSpawnAngle"));
        check(out, "bukkit", 20, world.getSpawnLocation().getBlockX());
    }

    @SuppressWarnings("unchecked")
    private static void tables(List<String> out) throws Exception {
        var sounds = (Map<EntityType<?>, SoundEvent>) constant(Class.forName("net.minecraft.world.entity.animal.Parrot"), "MOB_SOUND_MAP");
        check(out, "sounds", 36, sounds.size());
        check(out, "no unknown sound", false, sounds.containsValue(null) || sounds.containsKey(null));
        check(out, "cave spider", "minecraft:entity.parrot.imitate.spider", sounds.get(EntityType.CAVE_SPIDER).getLocation().toString());

        var style = net.minecraft.world.entity.ai.attributes.Attribute.class.getMethod("getStyle", boolean.class);   // 몸통은 전체 껍데기에만 있다
        check(out, "good", ChatFormatting.BLUE, style.invoke(Attributes.MAX_HEALTH.value(), true));
        check(out, "bad", ChatFormatting.RED, style.invoke(Attributes.BURNING_TIME.value(), true));
        check(out, "neither", ChatFormatting.GRAY, style.invoke(Attributes.SCALE.value(), false));

        Class<?> grass = Class.forName("net.minecraft.world.level.GrassColor");
        check(out, "no colour picture on a server", 0, grass.getMethod("get", double.class, double.class).invoke(null, 0.5, 0.5));
        int[] pixels = new int[65536];
        java.util.Arrays.fill(pixels, 77);
        grass.getMethod("init", int[].class).invoke(null, (Object) pixels);
        check(out, "colour", 77, grass.getMethod("get", double.class, double.class).invoke(null, 0.5, 0.5));
        grass.getMethod("init", int[].class).invoke(null, (Object) new int[65536]);
    }

    private static LivingEntity spawn(EntityType<?> type) {
        Entity m = type.create(level, EntitySpawnReason.COMMAND);
        m.moveTo(4.5, 100.0, 4.5, 0.0F, 0.0F);
        level.addFreshEntity(m, SpawnReason.CUSTOM);
        return (LivingEntity) m;
    }

    private static void mobs(List<String> out) throws Exception {
        LivingEntity zombie = spawn(EntityType.ZOMBIE);
        double adult = zombie.getAttributeValue(Attributes.MOVEMENT_SPEED);
        call(zombie, "setBaby", true);
        check(out, "baby", true, call(zombie, "isBaby"));
        check(out, "baby speed", adult * 1.5, zombie.getAttributeValue(Attributes.MOVEMENT_SPEED));
        call(zombie, "setBaby", false);
        check(out, "adult speed", adult, zombie.getAttributeValue(Attributes.MOVEMENT_SPEED));

        for (EntityType<?> type : List.of(EntityType.CHICKEN, EntityType.PARROT)) {
            LivingEntity bird = spawn(type);
            String c = bird.getClass().getSimpleName() + "$";
            check(out, type + " first flap", 1.0F, get(bird, c + "nextFlap"));
            check(out, type + " not flapping", false, call(bird, "isFlapping"));
            set(bird, c + "flapSpeed", 1.0F);
            set(bird, c + "nextFlap", -1.0F);
            check(out, type + " flapping", true, call(bird, "isFlapping"));
            call(bird, "onFlap");
            check(out, type + " next flap", 0.5F, get(bird, c + "nextFlap"));
            bird.discard();
        }
        zombie.discard();
    }
}
