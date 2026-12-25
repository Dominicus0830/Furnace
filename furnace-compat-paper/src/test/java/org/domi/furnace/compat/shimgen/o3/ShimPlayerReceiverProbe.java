package org.domi.furnace.compat.shimgen.o3;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.server.level.ServerPlayer;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;

/** 접속한 플레이어의 NMS 객체에 쓰기를 부르고 서버 플레이어 값이 바뀌었는지 본다(몸통 복사에만 있는 메서드라 리플렉션). 돌려줌: 틀린 것. */
public final class ShimPlayerReceiverProbe {

    private static final List<String> OUT = new ArrayList<>();
    private static Object player;

    public static List<String> run() throws Exception {
        var server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).gameRule("doMobSpawning", "false").plugin(CompatTestPlugin.class).start();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            server.join("Walker");
            server.awaitPlayersTicking();
            CraftPlayer bukkit = (CraftPlayer) Bukkit.getOnlinePlayers().iterator().next();
            ServerPlayer nms = bukkit.getHandle();
            player = nms;
            var at = nms.blockPosition();
            server.onRegion(new org.domi.furnace.api.world.BlockPos(at.getX(), at.getY(), at.getZ()), () -> {
                check(org.domi.furnace.api.internal.Internals.get().entityNow(bukkit.furnaceHandle(), org.domi.furnace.server.entity.Player.class), at);
                return null;
            });
        } finally {
            server.close();
        }
        return OUT;
    }

    private static void check(org.domi.furnace.server.entity.Player p, Object at) {
        float yaw = p.yaw();
        call("setYHeadRot", yaw + 20.0F);
        expect("yHeadRot", yaw + 20.0F, call("getYHeadRot"));
        call("setSilent", true);
        expect("silent", true, p.vitals().silent());
        expect("isSilent", true, call("isSilent"));
        call("setSilent", false);
        call("setNoGravity", true);
        expect("noGravity", true, p.vitals().noGravity());
        call("setNoGravity", false);
        call("setCustomNameVisible", true);
        expect("customNameVisible", true, p.vitals().customNameVisible());
        call("setCustomNameVisible", false);
        call("setSharedFlagOnFire", true);
        expect("on fire flag", 1, p.sharedFlags() & 1);
        call("setSharedFlagOnFire", false);
        call("setSleepingPos", at);
        expect("sleeping", true, p.isSleeping());
        call("clearSleepingPos");
        expect("awake", false, p.isSleeping());
        call("startUsingItem", enumOf("net.minecraft.world.InteractionHand", "MAIN_HAND"), true);
        expect("using", 0, p.usingHand);
        call("stopUsingItem");
        expect("stopped", -1, p.usingHand);
        call("animateHurt", 0.0F);
        call("setJumping", true);
        expect("jumping", true, p.inputJumping());
        call("setJumping", false);
        call("setSpeed", 0.5F);
        expect("speed", 0.5F, p.nmsSpeed());   // getSpeed 는 바닐라 Player 가 속성 값을 돌려준다
        call("setScore", 7);
        expect("score", 7, p.vitals().score());
        call("setScore", 0);
        call("push", 0.1, 0.0, 0.0);
        call("knockback", 0.4, 1.0, 0.0);
        call("extinguishFire");
        call("getRemovalReason");
        call("isInWall");
        call("detectEquipmentUpdatesPublic");
        call("setPose", enumOf("net.minecraft.world.entity.Pose", "CROUCHING"));
        expect("pose", 5, p.pose());
        call("setYBodyRot", 30.0F);
        expect("yBodyRot", 30.0F, call("getVisualRotationYInDegrees"));
        call("getAttackAnim", 1.0F);
        call("getPreciseBodyRotation", 1.0F);
        double x = p.x(), y = p.y(), z = p.z();
        call("move", enumOf("net.minecraft.world.entity.MoverType", "SELF"), vec(0.3, 0.0, 0.0));
        expect("moved", x + 0.3, p.x());
        call("move", enumOf("net.minecraft.world.entity.MoverType", "SELF"), vec(0.0, -1.0, 0.0));
        expect("stopped by ground", -60.0, p.y());   // 평지 월드의 땅
        call("travel", vec(0.0, 0.0, 1.0));
        p.setPosRaw(x, y, z);
        for (String method : new String[] {"tick", "baseTick", "rideTick", "doTick", "aiStep"}) {
            expect("fake " + method, "ok", fake(method));
        }
        connectedTicks(p);
        call("kill", ((net.minecraft.world.entity.Entity) player).level());   // hurt(genericKill) — 접속 직후 무적을 지난다
        expect("dead", true, p.vitals().isDeadOrDying());
    }

    /** 접속한 플레이어의 덤 틱: 부를 때마다 그 메서드의 몫만 한 번 더 돈다(tickCount 는 그대로). */
    private static void connectedTicks(org.domi.furnace.server.entity.Player p) {
        var speed = org.domi.furnace.server.effect.MobEffect.SPEED;
        p.vitals().addEffect(new org.domi.furnace.server.effect.MobEffectInstance(speed, 200));
        int ticks = p.vitals().tickCount(), strength = p.attackStrengthTicker;
        call("tick");
        expect("tick keeps effects", 200, p.vitals().getEffect(speed).duration());
        call("baseTick");
        expect("baseTick effect", 199, p.vitals().getEffect(speed).duration());
        call("aiStep");
        expect("aiStep keeps effects", 199, p.vitals().getEffect(speed).duration());
        call("doTick");
        expect("doTick effect", 198, p.vitals().getEffect(speed).duration());
        expect("doTick attack strength", strength + 1, p.attackStrengthTicker);
        call("rideTick");
        expect("tickCount", ticks, p.vitals().tickCount());
    }

    private static Object vec(double x, double y, double z) {
        try {
            return Class.forName("net.minecraft.world.phys.Vec3", true, player.getClass().getClassLoader()).getConstructor(double.class, double.class, double.class).newInstance(x, y, z);
        } catch (ReflectiveOperationException e) {
            OUT.add("Vec3: " + e);
            return null;
        }
    }

    /** 접속시키지 않고 만든 플레이어에게 틱 메서드를 부른다. */
    private static String fake(String method) {
        try {
            ClassLoader l = player.getClass().getClassLoader();
            Class<?> server = Class.forName("net.minecraft.server.MinecraftServer", true, l);
            Class<?> info = Class.forName("net.minecraft.server.level.ClientInformation", true, l);
            Object level = player.getClass().getMethod("serverLevel").invoke(player);
            var ctor = player.getClass().getConstructor(server, level.getClass(), com.mojang.authlib.GameProfile.class, info);
            Object fake = ctor.newInstance(server.getMethod("getServer").invoke(null), level,
                    new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "fake"), info.getMethod("createDefault").invoke(null));
            var m = fake.getClass().getMethod(method);
            m.setAccessible(true);
            m.invoke(fake);
            return "ok";
        } catch (InvocationTargetException e) {
            return String.valueOf(e.getCause());
        } catch (ReflectiveOperationException e) {
            return "setup " + e;
        }
    }

    private static Object enumOf(String type, String name) {
        try {
            for (Object c : Class.forName(type, true, player.getClass().getClassLoader()).getEnumConstants()) if (((Enum<?>) c).name().equals(name)) return c;
        } catch (ClassNotFoundException e) {
            OUT.add(type + ": " + e);
        }
        return null;
    }

    private static Object call(String name, Object... args) {
        for (Class<?> c = player.getClass(); c != null; c = c.getSuperclass()) {
            for (Method m : c.getDeclaredMethods()) {
                if (!m.getName().equals(name) || m.getParameterCount() != args.length || !fits(m, args)) continue;
                try {
                    m.setAccessible(true);
                    return m.invoke(player, args);
                } catch (InvocationTargetException e) {
                    OUT.add(name + ": " + e.getCause());
                    return null;
                } catch (ReflectiveOperationException e) {
                    OUT.add(name + ": " + e);
                    return null;
                }
            }
        }
        OUT.add(name + ": no such method");
        return null;
    }

    private static boolean fits(Method m, Object[] args) {
        Class<?>[] types = m.getParameterTypes();
        for (int i = 0; i < types.length; i++) {
            Class<?> t = types[i].isPrimitive() ? java.lang.invoke.MethodType.methodType(types[i]).wrap().returnType() : types[i];
            if (!t.isInstance(args[i])) return false;
        }
        return true;
    }

    private static void expect(String what, Object want, Object got) {
        if (!Objects.equals(want, got)) OUT.add(what + ": expected " + want + " but was " + got);
    }
}
