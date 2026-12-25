package org.domi.furnace.compat.shimgen.o3;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.gen.FieldRedirects;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;

/** 몹이 쥔 부품과 플러그인이 만드는 엔티티(2026-12-22, docs/compat/entity-held-parts-2026-12-22.md) — 전체 껍데기 쪽({@link HeldPartsShellTest}). */
public final class ShimHeldPartsProbe {
    private static FurnaceTestServer server;
    private static ServerLevel level;
    private static org.domi.furnace.api.world.BlockPos at;

    private ShimHeldPartsProbe() {}

    private static <T> T on(Supplier<T> task) { return server.onRegion(at, task); }

    private static void check(List<String> out, String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    private static RuntimeException rethrow(InvocationTargetException e) {
        return e.getCause() instanceof RuntimeException r ? r : new IllegalStateException(e.getCause());
    }

    /** 플러그인의 GETFIELD 가 바뀌어 부르는 접근자. */
    private static Object get(Object self, String field) {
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

    private static void set(Object self, String field, Object value) {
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

    /** 이름과 인자 수로 찾은 메서드(하위 → 상위). */
    private static Object call(Object self, String name, Object... args) {
        for (Class<?> c = self.getClass(); c != null; c = c.getSuperclass()) {
            for (Method m : c.getDeclaredMethods()) {
                if (!m.getName().equals(name) || m.getParameterCount() != args.length || m.isBridge()) continue;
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

    private static Entity make(EntityType<?> type, double dx, double dz) {
        Entity m = type.create(level, EntitySpawnReason.COMMAND);
        m.moveTo(at.x() + dx, at.y(), at.z() + dz, 0.0F, 0.0F);
        return m;
    }

    private static Entity spawn(EntityType<?> type, double dx, double dz) {
        Entity m = make(type, dx, dz);
        if (!on(() -> level.addFreshEntity(m, SpawnReason.CUSTOM))) throw new IllegalStateException("not added: " + type);
        return m;
    }

    /** 이름과 인자 수로 찾은 정적 메서드. */
    private static Object callStatic(Class<?> owner, String name, Object... args) {
        for (Method m : owner.getDeclaredMethods()) {
            if (!m.getName().equals(name) || m.getParameterCount() != args.length || !java.lang.reflect.Modifier.isStatic(m.getModifiers())) continue;
            try {
                m.setAccessible(true);
                return m.invoke(null, args);
            } catch (InvocationTargetException e) {
                throw rethrow(e);
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }
        throw new IllegalStateException("no static method " + name + " in " + owner);
    }

    /** 앞 인자들의 형이 맞는 생성자. */
    private static Object construct(Class<?> type, Object... args) {
        for (var c : type.getDeclaredConstructors()) {
            Class<?>[] p = c.getParameterTypes();
            if (p.length != args.length) continue;
            boolean fits = true;
            for (int i = 0; i < p.length; i++) fits &= p[i].isPrimitive() || p[i].isInstance(args[i]);
            if (!fits) continue;
            try {
                c.setAccessible(true);
                return c.newInstance(args);
            } catch (InvocationTargetException e) {
                throw rethrow(e);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }
        throw new IllegalStateException("no constructor of " + type + " takes " + List.of(args));
    }

    public static List<String> run() throws Exception {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        List<String> out = new ArrayList<>();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            var tp = server.join("Parts");
            server.awaitPlayersTicking();
            var loc = tp.player().location();
            at = new org.domi.furnace.api.world.BlockPos((int) Math.floor(loc.x()), (int) Math.floor(loc.y()), (int) Math.floor(loc.z()));
            level = ((CraftWorld) Bukkit.getWorlds().get(0)).getHandle();
            ServerPlayer sp = ((CraftPlayer) Compat.player(tp.player())).getHandle();
            guarded(out, "vibrations", () -> vibrations(out));
            guarded(out, "warden poses", () -> wardenPoses(out));
            guarded(out, "drowned", () -> drowned(out));
            guarded(out, "trades", () -> trades(out));
            guarded(out, "made by plugins", () -> madeByPlugins(out, sp));
            guarded(out, "motion", () -> motion(out));
        } finally {
            server.close();
        }
        return out;
    }

    /** 한 묶음이 던져도 나머지를 마저 본다. */
    private static void guarded(List<String> out, String what, Runnable part) {
        try {
            part.run();
        } catch (RuntimeException | LinkageError e) {
            var at = new java.io.StringWriter();
            e.printStackTrace(new java.io.PrintWriter(at));
            out.add(what + " threw " + at);
        }
    }

    private static void vibrations(List<String> out) {
        for (EntityType<?> type : List.of(EntityType.ALLAY, EntityType.WARDEN)) {
            Entity mob = spawn(type, 0.5, 0.5);
            on(() -> {
                Object data = call(mob, "getVibrationData");
                check(out, type + " same data", true, data == call(mob, "getVibrationData"));
                check(out, type + " no vibration", null, call(data, "getCurrentVibration"));
                call(data, "setTravelTimeInTicks", 7);
                check(out, type + " travel time", 7, call(data, "getTravelTimeInTicks"));
                check(out, type + " saved travel time", 7, mob.saveWithoutId(new CompoundTag()).getCompound("listener").getInt("event_delay"));
                check(out, type + " candidate", java.util.Optional.empty(), call(call(data, "getSelectionStrategy"), "chosenCandidate", 0L));
                Object user = call(mob, "getVibrationUser");
                check(out, type + " same user", true, user == call(mob, "getVibrationUser"));
                check(out, type + " radius", 16, call(user, "getListenerRadius"));
                var listeners = new ArrayList<Object>();
                call(mob, "updateDynamicGameEventListener", (java.util.function.BiConsumer<Object, Object>) (l, w) -> listeners.add(call(l, "getListener")));
                check(out, type + " listeners", type == EntityType.ALLAY ? 2 : 1, listeners.size());
                for (Object l : listeners) check(out, type + " " + l.getClass().getSimpleName() + " radius", l.getClass().getSimpleName().endsWith("JukeboxListener") ? 10 : 16, call(l, "getListenerRadius"));
                // 자료 통째 대입(저장에서 읽기)
                CompoundTag tag = mob.saveWithoutId(new CompoundTag());
                tag.getCompound("listener").putInt("event_delay", 3);
                call(mob, "readAdditionalSaveData", tag);
                check(out, type + " loaded travel time", 3, call(data, "getTravelTimeInTicks"));
                mob.discard();
                return null;
            });
        }
    }

    private static void wardenPoses(List<String> out) {
        Entity warden = spawn(EntityType.WARDEN, 0.5, 0.5);
        on(() -> {
            Object roar = get(warden, "Warden$roarAnimationState");
            check(out, "not roaring", false, call(roar, "isStarted"));
            warden.setPose(net.minecraft.world.entity.Pose.ROARING);
            check(out, "same state object", true, roar == get(warden, "Warden$roarAnimationState"));
            check(out, "roaring", true, call(roar, "isStarted"));
            check(out, "not sniffing", false, call(get(warden, "Warden$sniffAnimationState"), "isStarted"));
            warden.setPose(net.minecraft.world.entity.Pose.SNIFFING);
            check(out, "sniffing", true, call(get(warden, "Warden$sniffAnimationState"), "isStarted"));
            check(out, "the roar is never stopped on a server", true, call(get(warden, "Warden$roarAnimationState"), "isStarted"));
            call(warden, "handleEntityEvent", (byte) 4);
            check(out, "the attack event stops the roar", false, call(get(warden, "Warden$roarAnimationState"), "isStarted"));
            warden.discard();
            return null;
        });
    }

    private static void drowned(List<String> out) {
        Mob drowned = (Mob) spawn(EntityType.DROWNED, 0.5, 0.5);
        on(() -> {
            Object water = get(drowned, "Drowned$waterNavigation"), ground = get(drowned, "Drowned$groundNavigation");
            check(out, "water kind", true, water instanceof net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation);
            check(out, "same view", true, water == get(drowned, "Drowned$waterNavigation"));
            call(drowned, "updateSwimming");
            check(out, "on land", true, drowned.getNavigation() == ground);
            check(out, "not swimming", false, call(drowned, "isSwimming"));
            set(drowned, "Mob$navigation", water);
            check(out, "field write", true, drowned.getNavigation() == water);
            call(drowned, "updateSwimming");
            check(out, "back on land", true, drowned.getNavigation() == ground);
            try {
                set(drowned, "Mob$navigation", new net.minecraft.world.entity.ai.navigation.GroundPathNavigation(drowned, level));
                out.add("a navigation made by a plugin was accepted");
            } catch (org.domi.furnace.compat.nms.UnsupportedNmsCall expected) {
                // 서버 몹은 플러그인 길찾기로 걷지 못한다
            }
            drowned.discard();
            return null;
        });
        Entity donkey = spawn(EntityType.DONKEY, 0.5, 0.5);
        on(() -> {
            call(donkey, "setBaby", true);
            var d = (net.minecraft.world.entity.EntityDimensions) call(donkey, "getDefaultDimensions", net.minecraft.world.entity.Pose.STANDING);
            check(out, "baby donkey height", 0.75F, d.height());
            donkey.discard();
            return null;
        });
    }

    private static void trades(List<String> out) {
        Entity farmer = spawn(EntityType.VILLAGER, 0.5, 0.5);
        on(() -> {
            call(farmer, "setVillagerData", call(call(call(farmer, "getVillagerData"), "setProfession", net.minecraft.world.entity.npc.VillagerProfession.FARMER), "setLevel", 1));
            int before = ((List<?>) call(farmer, "getOffers")).size();
            call(farmer, "updateTrades");
            check(out, "two more offers", before + 2, ((List<?>) call(farmer, "getOffers")).size());
            var made = construct(net.minecraft.world.entity.npc.Villager.class, EntityType.VILLAGER, level, net.minecraft.world.entity.npc.VillagerType.DESERT);
            check(out, "villager type", net.minecraft.world.entity.npc.VillagerType.DESERT, call(call(made, "getVillagerData"), "getType"));
            // 생성자가 월드 밖에서 켠 문 열기(Paper 생성자)는 넣은 뒤에도 남는다
            var nav = (net.minecraft.world.entity.ai.navigation.GroundPathNavigation) ((net.minecraft.world.entity.Mob) made).getNavigation();
            check(out, "opens doors before adding", true, nav.canOpenDoors());
            check(out, "floats before adding", true, nav.canFloat());
            nav.setCanFloat(false);
            check(out, "villager added", true, level.addFreshEntity((Entity) made));
            nav = (net.minecraft.world.entity.ai.navigation.GroundPathNavigation) ((net.minecraft.world.entity.Mob) made).getNavigation();
            check(out, "opens doors after adding", true, nav.canOpenDoors());
            check(out, "float setting carried over", false, nav.canFloat());
            ((Entity) made).discard();
            farmer.discard();
            return null;
        });
    }

    private static void madeByPlugins(List<String> out, ServerPlayer sp) {
        on(() -> {
            var hook = (net.minecraft.world.entity.projectile.FishingHook) construct(net.minecraft.world.entity.projectile.FishingHook.class, sp, level, 3, 200);
            check(out, "luck", 3, get(hook, "FishingHook$luck"));
            check(out, "lure speed", 200, get(hook, "FishingHook$lureSpeed"));
            check(out, "owner", sp, call(hook, "getOwner"));
            check(out, "hooks are never culled", true, get(hook, "Entity$noCulling"));
            var speed = hook.getDeltaMovement();
            check(out, "thrown", true, speed.lengthSqr() > 0.01);
            check(out, "hook added", true, level.addFreshEntity(hook));
            check(out, "speed after adding", speed, hook.getDeltaMovement());
            check(out, "the player holds the hook", hook, get(sp, "Player$fishing"));
            check(out, "server hook luck", 3, get(hook, "FishingHook$luck"));
            check(out, "server lure speed", 200, get(hook, "FishingHook$lureSpeed"));
            hook.discard();
            return null;
        });
        Class<?> cart = net.minecraft.world.entity.vehicle.AbstractMinecart.class;
        for (var type : List.<net.minecraft.world.entity.EntityType<?>>of(net.minecraft.world.entity.EntityType.MINECART, net.minecraft.world.entity.EntityType.CHEST_MINECART,
                net.minecraft.world.entity.EntityType.FURNACE_MINECART, net.minecraft.world.entity.EntityType.TNT_MINECART, net.minecraft.world.entity.EntityType.SPAWNER_MINECART,
                net.minecraft.world.entity.EntityType.HOPPER_MINECART, net.minecraft.world.entity.EntityType.COMMAND_BLOCK_MINECART)) {
            on(() -> {
                var made = (Entity) callStatic(cart, "createMinecart", level, at.x() + 0.5, (double) at.y(), at.z() + 0.5, type,
                        EntitySpawnReason.DISPENSER, new ItemStack(Items.MINECART), null);
                check(out, type + " cart type", type, made.getType());
                if (type == net.minecraft.world.entity.EntityType.SPAWNER_MINECART) {
                    Object spawner = call(made, "getSpawner");
                    check(out, "spawner field", true, spawner == get(made, "MinecartSpawner$spawner"));
                }
                check(out, type + " cart added", true, level.addFreshEntity(made));
                if (made instanceof net.minecraft.world.entity.vehicle.MinecartSpawner) ((Runnable) get(made, "MinecartSpawner$ticker")).run();
                if (made instanceof net.minecraft.world.entity.vehicle.MinecartCommandBlock) {
                    call(call(made, "getCommandBlock"), "setCommand", "say hi");
                    check(out, "command", "say hi", made.saveWithoutId(new CompoundTag()).getString("Command"));
                }
                made.discard();
                return null;
            });
        }
        on(() -> {
            var item = (Entity) construct(net.minecraft.world.entity.item.ItemEntity.class, level, at.x() + 0.5, (double) at.y(), at.z() + 0.5, new ItemStack(Items.STONE, 5));
            set(item, "ItemEntity$frictionState", net.kyori.adventure.util.TriState.FALSE);
            check(out, "friction", net.kyori.adventure.util.TriState.FALSE, get(item, "ItemEntity$frictionState"));
            Object copy = call(item, "copy");
            check(out, "copied count", 5, ((ItemStack) call(copy, "getItem")).getCount());
            check(out, "copied bob offset", get(item, "ItemEntity$bobOffs"), get(copy, "ItemEntity$bobOffs"));
            check(out, "copy added", true, level.addFreshEntity((Entity) copy));
            check(out, "count after adding", 5, ((ItemStack) call(copy, "getItem")).getCount());
            ((ItemStack) call(copy, "getItem")).setCount(3);
            check(out, "the stack in the world is live", 3, ((ItemStack) call(copy, "getItem")).getCount());
            check(out, "bob offset after adding", get(item, "ItemEntity$bobOffs"), get(copy, "ItemEntity$bobOffs"));
            ((Entity) copy).discard();
            return null;
        });
    }

    /** Paper: 처음 자리를 잡을 때만 속도가 남고, 그 뒤 순간이동은 속도를 지운다. */
    private static void motion(List<String> out) {
        Entity cow = make(EntityType.COW, 0.5, 0.5);
        check(out, "used up by the first move", false, get(cow, "Entity$preserveMotion"));
        cow.setDeltaMovement(0.0, 0.5, 0.0);
        cow.moveTo(at.x() + 1.5, at.y(), at.z() + 0.5, 0.0F, 0.0F);
        check(out, "a second move stops it", net.minecraft.world.phys.Vec3.ZERO, cow.getDeltaMovement());
        cow.setDeltaMovement(0.0, 0.5, 0.0);
        set(cow, "Entity$preserveMotion", true);
        cow.moveTo(at.x() + 0.5, at.y(), at.z() + 0.5, 0.0F, 0.0F);
        check(out, "kept on request", new net.minecraft.world.phys.Vec3(0.0, 0.5, 0.0), cow.getDeltaMovement());
        check(out, "cows are culled", false, get(cow, "Entity$noCulling"));
        check(out, "an empty display is not culled", true, get(make(EntityType.TEXT_DISPLAY, 0.5, 0.5), "Entity$noCulling"));
    }
}
