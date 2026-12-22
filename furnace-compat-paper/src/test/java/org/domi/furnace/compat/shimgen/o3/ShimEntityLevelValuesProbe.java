package org.domi.furnace.compat.shimgen.o3;

import static org.domi.furnace.compat.shimgen.o3.ShimDragonWitherProbe.call;
import static org.domi.furnace.compat.shimgen.o3.ShimDragonWitherProbe.check;
import static org.domi.furnace.compat.shimgen.o3.ShimDragonWitherProbe.get;
import static org.domi.furnace.compat.shimgen.o3.ShimDragonWitherProbe.set;

import com.mojang.serialization.Dynamic;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameRules;
import org.bukkit.Bukkit;
import org.bukkit.GameRule;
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
            part(out, "rules", () -> rules(out));
            part(out, "standalone", () -> standalone(out));
            part(out, "visitor", () -> visitor(out));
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

    /** 월드의 규칙: 저장 꼴·복사(따로 떨어진 값)·옮기기. */
    private static void rules(List<String> out) throws Exception {
        GameRules live = level.getGameRules();
        world.setGameRule(GameRule.DO_FIRE_TICK, false);
        world.setGameRule(GameRule.RANDOM_TICK_SPEED, 7);
        CompoundTag tag = live.createTag();
        check(out, "createTag size", 51, tag.getAllKeys().size());
        check(out, "createTag bool", "false", tag.getString("doFireTick"));
        check(out, "createTag int", "7", tag.getString("randomTickSpeed"));

        GameRules copy = live.copy();
        check(out, "copy", 7, copy.getInt(GameRules.RULE_RANDOMTICKING));
        copy.getRule(GameRules.RULE_RANDOMTICKING).set(9, null);
        copy.getRule(GameRules.RULE_DOFIRETICK).set(true, null);
        check(out, "the copy is its own", 7, world.getGameRuleValue(GameRule.RANDOM_TICK_SPEED));

        live.assignFrom(copy, level);
        check(out, "assignFrom int", 9, world.getGameRuleValue(GameRule.RANDOM_TICK_SPEED));
        check(out, "assignFrom bool", true, world.getGameRuleValue(GameRule.DO_FIRE_TICK));

        CompoundTag saved = new CompoundTag();
        saved.putString("keepInventory", "true");
        saved.putString("spawnRadius", "x");
        GameRules loaded = new GameRules(new Dynamic<>(NbtOps.INSTANCE, saved));
        check(out, "loaded", true, loaded.getBoolean(GameRules.RULE_KEEPINVENTORY));
        check(out, "a broken number is 0", 0, loaded.getInt(GameRules.RULE_SPAWN_RADIUS));
        check(out, "missing rule keeps the default", 3, loaded.getInt(GameRules.RULE_RANDOMTICKING));
        check(out, "loading does not touch the world", false, world.getGameRuleValue(GameRule.KEEP_INVENTORY));

        live.getRule(GameRules.RULE_REDUCEDDEBUGINFO).set(true, level);
        check(out, "a rule that tells players", true, world.getGameRuleValue(GameRule.REDUCED_DEBUG_INFO));
        live.getRule(GameRules.RULE_REDUCEDDEBUGINFO).set(false, level);
        world.setGameRule(GameRule.RANDOM_TICK_SPEED, 3);
    }

    /** 어느 묶음에도 없는 값. */
    @SuppressWarnings("unchecked")
    private static void standalone(List<String> out) throws Exception {
        Map<GameRules.Key<?>, GameRules.Type<?>> types = (Map<GameRules.Key<?>, GameRules.Type<?>>) constant(GameRules.class, "GAME_RULE_TYPES");
        var type = (GameRules.Type<GameRules.IntegerValue>) types.get(GameRules.RULE_SPAWN_CHUNK_RADIUS);
        GameRules.IntegerValue v = type.createRule();
        check(out, "default", 2, v.get());
        check(out, "tryDeserialize", true, v.tryDeserialize("5"));
        check(out, "value", 5, v.get());
        check(out, "out of range", false, v.tryDeserialize("33"));
        check(out, "kept", 5, v.get());
        check(out, "category", GameRules.Category.MISC, GameRules.RULE_SPAWN_CHUNK_RADIUS.getCategory());
        var arg = type.createArgument("value");
        check(out, "argument", "value", arg.getName());
    }

    private static void visitor(List<String> out) {
        List<String> seen = new ArrayList<>();
        int[] kinds = new int[2];
        GameRules.visitGameRuleTypes(new GameRules.GameRuleTypeVisitor() {
            @Override
            public <T extends GameRules.Value<T>> void visit(GameRules.Key<T> key, GameRules.Type<T> type) { seen.add(key.getId()); }

            @Override
            public void visitBoolean(GameRules.Key<GameRules.BooleanValue> key, GameRules.Type<GameRules.BooleanValue> type) { kinds[0]++; }

            @Override
            public void visitInteger(GameRules.Key<GameRules.IntegerValue> key, GameRules.Type<GameRules.IntegerValue> type) { kinds[1]++; }
        });
        check(out, "rules seen", 51, seen.size());
        check(out, "in name order", seen.stream().sorted().toList(), seen);
        check(out, "kinds", 51, kinds[0] + kinds[1]);
        check(out, "integers", 11, kinds[1]);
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
        Entity m = type.create(level);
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
