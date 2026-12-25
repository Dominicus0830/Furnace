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

/** 죽음 처리·엔티티 이벤트·번호 바꾸기(2026-12-22, docs/compat/entity-death-2026-12-22.md) — 전체 껍데기 쪽({@link EntityDeathShellTest}). */
public final class ShimEntityDeathProbe {
    private static FurnaceTestServer server;
    private static ServerLevel level;
    private static org.domi.furnace.api.world.BlockPos at;

    private ShimEntityDeathProbe() {}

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

    /** 보기가 든 필드(접근자가 없다)를 읽는다. 값을 주면 먼저 쓴다. */
    private static Object field(Object self, String name, Object... value) {
        for (Class<?> c = self.getClass(); c != null; c = c.getSuperclass()) {
            for (var f : c.getDeclaredFields()) {
                if (!f.getName().equals(name)) continue;
                try {
                    f.setAccessible(true);
                    if (value.length == 1) f.set(self, value[0]);
                    return f.get(self);
                } catch (IllegalAccessException e) {
                    throw new IllegalStateException(e);
                }
            }
        }
        throw new IllegalStateException("no field " + name + " in " + self.getClass());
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

    public static List<String> run() throws Exception {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        List<String> out = new ArrayList<>();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            var tp = server.join("Death");
            server.awaitPlayersTicking();
            var loc = tp.player().location();
            at = new org.domi.furnace.api.world.BlockPos((int) Math.floor(loc.x()), (int) Math.floor(loc.y()), (int) Math.floor(loc.z()));
            level = ((CraftWorld) Bukkit.getWorlds().get(0)).getHandle();
            ServerPlayer sp = ((CraftPlayer) Compat.player(tp.player())).getHandle();
            mobs(out);
            numbers(out, sp);
            player(out, sp);
        } finally {
            server.close();
        }
        return out;
    }

    private static void mobs(List<String> out) {
        var cow = (net.minecraft.world.entity.LivingEntity) spawn(EntityType.COW, 2.5, 0.5);
        on(() -> {
            float before = cow.getHealth();
            cow.die(level.damageSources().lava());
            check(out, "die leaves the health", before, cow.getHealth());
            check(out, "dead", true, get(cow, "LivingEntity$dead"));
            check(out, "dying pose", net.minecraft.world.entity.Pose.DYING, call(cow, "getPose"));
            return null;
        });
        // 이름 붙은 몹(Paper 몸통의 이름 붙은 죽음 기록 갈래)과 하위 클래스가 재정의한 die 도 서버 쪽 가상 호출 하나로 간다
        var villager = (net.minecraft.world.entity.LivingEntity) spawn(EntityType.VILLAGER, 4.5, 0.5);
        on(() -> {
            villager.die(level.damageSources().generic());
            check(out, "villager dead", true, get(villager, "LivingEntity$dead"));
            return null;
        });
        // 엔티티 이벤트 3: 바닐라 몸통이 체력 0 → die(generic)
        var pig = (net.minecraft.world.entity.LivingEntity) spawn(EntityType.PIG, 0.5, 2.5);
        on(() -> {
            pig.setHealth(0.0F);
            check(out, "NMS setHealth(0) only sets the value", false, get(pig, "LivingEntity$dead"));
            pig.setHealth(5.0F);
            call(pig, "handleEntityEvent", (byte) 3);
            check(out, "event 3 empties the health", 0.0F, pig.getHealth());
            check(out, "event 3 kills", true, get(pig, "LivingEntity$dead"));
            return null;
        });
        var wolf = spawn(EntityType.WOLF, 2.5, 2.5);
        on(() -> {
            call(wolf, "handleEntityEvent", (byte) 8);
            check(out, "wolf shaking", true, get(wolf, "Wolf$isShaking"));
            call(wolf, "handleEntityEvent", (byte) 56);
            check(out, "wolf stops shaking", false, get(wolf, "Wolf$isShaking"));
            return null;
        });
        var loose = (net.minecraft.world.entity.LivingEntity) make(EntityType.COW, 0.5, 0.5);
        try {
            loose.die(level.damageSources().generic());
            out.add("die outside a world must be refused");
        } catch (org.domi.furnace.compat.nms.UnsupportedNmsCall expected) {
        }
    }

    private static void numbers(List<String> out, ServerPlayer sp) {
        Entity stand = make(EntityType.ARMOR_STAND, 0.5, 4.5);
        stand.setId(1_900_000_001);
        check(out, "new number", 1_900_000_001, stand.getId());
        if (!on(() -> level.addFreshEntity(stand, SpawnReason.CUSTOM))) out.add("stand not added");
        on(() -> {
            check(out, "the number survives the add", 1_900_000_001, stand.getId());
            check(out, "found by number", stand, level.getEntity(1_900_000_001));
            try {
                stand.setId(7);
                out.add("a live entity must keep its number");
            } catch (org.domi.furnace.compat.nms.UnsupportedNmsCall expected) {
            }
            return null;
        });
        // 바닐라 클라이언트 쪽: 추가 패킷으로 엔티티 되만들기
        var uuid = java.util.UUID.randomUUID();
        for (EntityType<?> type : List.of(EntityType.ARMOR_STAND, EntityType.COW, EntityType.SNOWBALL, EntityType.SHULKER)) {
            Entity copy = make(type, 0.5, 0.5);
            var packet = new net.minecraft.network.protocol.game.ClientboundAddEntityPacket(77, uuid, at.x() + 3.0, at.y() + 1.0, at.z() + 3.0, 0.0F, 90.0F, type, 0,
                    net.minecraft.world.phys.Vec3.ZERO, 0.0);
            call(copy, "recreateFromPacket", packet);
            check(out, type + " number", 77, copy.getId());
            check(out, type + " uuid", uuid, copy.getUUID());
            check(out, type + " x", at.x() + 3.0, copy.getX());
            check(out, type + " codec base", new net.minecraft.world.phys.Vec3(at.x() + 3.0, at.y() + 1.0, at.z() + 3.0),
                    field(call(copy, "getPositionCodec"), "base"));
        }
        var npc = new ServerPlayer(level.getServer(), level, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "Npc"),
                net.minecraft.server.level.ClientInformation.createDefault());
        npc.setId(1_900_000_002);
        check(out, "fake player number", 1_900_000_002, npc.getId());
        check(out, "fake player Bukkit number", 1_900_000_002, npc.getBukkitEntity().getEntityId());
        try {
            sp.setId(8);
            out.add("a connected player must keep its number");
        } catch (org.domi.furnace.compat.nms.UnsupportedNmsCall expected) {
        }
    }

    private static void player(List<String> out, ServerPlayer sp) throws InterruptedException {
        on(() -> {
            sp.getInventory().add(new ItemStack(Items.DIAMOND, 3));
            check(out, "carries diamonds", 3, sp.getInventory().countItem(Items.DIAMOND));
            sp.die(level.damageSources().generic());
            check(out, "health untouched", 20.0F, sp.getHealth());
            return null;
        });
        // 떨구기는 접속 처리기를 한 번 거쳐 플레이어 region 에서 돈다(피해로 죽을 때와 같은 길)
        for (int i = 0; i < 100 && on(() -> sp.getInventory().countItem(Items.DIAMOND)) > 0; i++) Thread.sleep(50);
        check(out, "drops everything", 0, on(() -> sp.getInventory().countItem(Items.DIAMOND)));
    }
}
