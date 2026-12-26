package org.domi.furnace.compat.shimgen.o3;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemCooldowns;
import net.minecraft.world.item.Items;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.domi.furnace.api.internal.Internals;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.gen.FieldRedirects;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * 아이템 재사용 대기 보기(2026-12-21) — shim 쪽. {@link PortalCooldownsShimTest} 가 따로 된 로더(전체 껍데기 jar 가 앞)에 올려 부른다.
 * {@code Player.cooldowns}: 보기(Paper 처럼 ServerItemCooldowns)의 걸기·틱·지우기가 서버 플레이어의 대기 표이고, Paper 몸통 getCooldowns 가 같은 객체를 준다.
 * 플러그인 바이트코드의 GETFIELD 는 링커가 같은 {@link FieldRedirects} 접근자로 바꾸므로 여기서 접근자를 바로 부른다.
 */
public final class PortalCooldownsProbe {
    static FurnaceTestServer server;
    static BlockPos at;
    static org.domi.furnace.test.TestPlayer tp;

    private PortalCooldownsProbe() {}

    static <T> T on(Supplier<T> task) { return server.onRegion(at, task); }

    static void onRun(Runnable task) {
        on(() -> {
            task.run();
            return null;
        });
    }

    /** 플레이어 조작: 이미 플레이어 주인 스레드({@link #player} 안)라 보기가 서버를 바로 부른다. */
    static <T> T direct(Supplier<T> task) { return task.get(); }

    static void directRun(Runnable task) { task.run(); }

    /** 플레이어 주인 스레드에서 task 를 돌린다(시험 서버는 손 시계라 틱을 돌려 맡긴 일을 끝낸다). */
    static <T> T player(Supplier<T> task) {
        try {
            var f = Internals.get().withEntity(tp.player(), Object.class, ignored -> task.get());
            for (int i = 0; i < 200 && !f.isDone(); i++) server.tick(1);
            return (T) f.get(10, java.util.concurrent.TimeUnit.SECONDS);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    static void check(List<String> out, String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    @SuppressWarnings("unchecked")
    public static List<String> run() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        List<String> out = new ArrayList<>();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            tp = server.join("PortalProbe");
            server.tick(3);
            var loc = tp.player().location();
            at = new BlockPos((int) Math.floor(loc.x()), (int) Math.floor(loc.y()), (int) Math.floor(loc.z()));
            ServerLevel level = ((CraftWorld) Compat.player(tp.player()).getWorld()).getHandle();
            ServerPlayer sp = ((CraftPlayer) Compat.player(tp.player())).getHandle();
            var serverPlayer = (Supplier<org.domi.furnace.server.entity.Player>) () -> Internals.get().entityNow(tp.player(), org.domi.furnace.server.entity.Player.class);
            // ---- 아이템 재사용 대기(플레이어 주인 스레드에서)
            player(() -> {
            ItemCooldowns cd = FieldRedirects.get$Player$cooldowns(sp);
            check(out, "cooldowns same view", true, cd == FieldRedirects.get$Player$cooldowns(sp));
            check(out, "cooldowns is ServerItemCooldowns", true, cd instanceof net.minecraft.world.item.ServerItemCooldowns);
            try {
                Object viaBody = java.lang.invoke.MethodHandles.publicLookup()
                        .findVirtual(net.minecraft.world.entity.player.Player.class, "getCooldowns", java.lang.invoke.MethodType.methodType(ItemCooldowns.class)).invoke(sp);
                check(out, "getCooldowns body", true, viaBody == cd);
            } catch (Throwable t) {
                out.add("getCooldowns body: " + t);
            }
            check(out, "not on cooldown", false, cd.isOnCooldown(Items.ENDER_PEARL));
            cd.addCooldown(Items.ENDER_PEARL, 20);
            check(out, "api sees cooldown", 20, tp.player().itemCooldown("minecraft:ender_pearl"));
            check(out, "on cooldown", true, cd.isOnCooldown(Items.ENDER_PEARL));
            check(out, "percent full", 1.0F, cd.getCooldownPercent(Items.ENDER_PEARL, 0.0F));
            int t0 = FieldRedirects.get$ItemCooldowns$tickCount(cd);
            cd.tick();
            check(out, "tickCount advanced", t0 + 1, FieldRedirects.get$ItemCooldowns$tickCount(cd));
            check(out, "percent after a tick", 0.95F, cd.getCooldownPercent(Items.ENDER_PEARL, 0.0F));
            check(out, "cooldowns map", 1, FieldRedirects.get$ItemCooldowns$cooldowns(cd).size());
            cd.removeCooldown(Items.ENDER_PEARL);
            check(out, "removed", false, cd.isOnCooldown(Items.ENDER_PEARL));
            check(out, "api sees removal", 0, tp.player().itemCooldown("minecraft:ender_pearl"));
            return null;
            });
        } catch (Throwable t) {
            out.add("probe failed: " + t);
            for (var s : t.getStackTrace()) {
                out.add("  at " + s);
                if (out.size() > 40) break;
            }
        } finally {
            server.close();
        }
        return out;
    }
}
