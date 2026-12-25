package org.domi.furnace.compat.shimgen.o3;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PortalProcessor;
import net.minecraft.world.item.ItemCooldowns;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Portal;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.domi.furnace.api.internal.Internals;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.gen.FieldRedirects;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * 포털 처리기·아이템 재사용 대기 보기(2026-12-21) — shim 쪽. {@link PortalCooldownsShimTest} 가 따로 된 로더(전체 껍데기 jar 가 앞)에 올려 부른다.
 * <ul>
 *   <li>{@code Entity.portalProcess}: Paper 몸통 setAsInsidePortal 이 만든 처리기가 서버 처리기가 되고, 읽은 보기의 메서드가 서버 처리기에 닿는다(플레이어·몹).</li>
 *   <li>{@code Player.cooldowns}: 보기(Paper 처럼 ServerItemCooldowns)의 걸기·틱·지우기가 서버 플레이어의 대기 표이고, Paper 몸통 getCooldowns 가 같은 객체를 준다.</li>
 * </ul>
 * 플러그인 바이트코드의 GETFIELD·PUTFIELD 는 링커가 같은 {@link FieldRedirects} 접근자로 바꾸므로 여기서 접근자를 바로 부른다.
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

    /** 껍데기 전용 메서드(얇은 틀엔 없다 — Paper 몸통 setAsInsidePortal)는 반사로 부른다. */
    static void insidePortal(net.minecraft.world.entity.Entity e, Portal portal, net.minecraft.core.BlockPos pos) {
        try {
            java.lang.invoke.MethodHandles.publicLookup().findVirtual(net.minecraft.world.entity.Entity.class, "setAsInsidePortal",
                    java.lang.invoke.MethodType.methodType(void.class, Portal.class, net.minecraft.core.BlockPos.class)).invoke(e, portal, pos);
        } catch (Throwable t) {
            throw new IllegalStateException(t);
        }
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
            Portal nether = (Portal) Blocks.NETHER_PORTAL, end = (Portal) Blocks.END_PORTAL;
            var p1 = new net.minecraft.core.BlockPos(at.x() + 1, at.y(), at.z());

            // ---- 플레이어 포털 처리기
            player(() -> {
            check(out, "no processor at first", null, direct(() -> FieldRedirects.get$Entity$portalProcess(sp)));
            var made = new PortalProcessor(nether, p1);   // Paper 생성자(플레이어의 setAsInsidePortal 몸통은 isOnPortalCooldown 이 플레이어 줄이라 아직 막힌다)
            directRun(() -> FieldRedirects.set$Entity$portalProcess(sp, made));
            var sproc = direct(() -> serverPlayer.get().portalProcess());
            check(out, "server processor made", true, sproc != null);
            check(out, "server portal is the nether portal", true, sproc != null && sproc.portal() instanceof org.domi.furnace.server.block.types.NetherPortalBlock);
            check(out, "server entry", new org.domi.furnace.server.block.Pos(p1.getX(), p1.getY(), p1.getZ()), sproc == null ? null : sproc.getEntryPosition());
            PortalProcessor view = direct(() -> FieldRedirects.get$Entity$portalProcess(sp));
            check(out, "same view", true, view == direct(() -> FieldRedirects.get$Entity$portalProcess(sp)));
            check(out, "view entry", p1, direct(view::getEntryPosition));
            check(out, "view same portal", true, direct(() -> view.isSamePortal(nether)));
            check(out, "view other portal", false, direct(() -> view.isSamePortal(end)));
            check(out, "view inside", true, direct(view::isInsidePortalThisTick));
            check(out, "view time", 0, direct(view::getPortalTime));
            check(out, "process (not yet)", false, direct(() -> view.processPortalTeleportation(level, sp, true)));
            check(out, "time after process", 1, direct(view::getPortalTime));
            check(out, "server time after process", 1, direct(() -> serverPlayer.get().portalProcess().getPortalTime()));
            check(out, "inside cleared", false, direct(view::isInsidePortalThisTick));
            directRun(() -> view.setAsInsidePortalThisTick(true));
            check(out, "server inside", true, direct(() -> serverPlayer.get().portalProcess().isInsidePortalThisTick()));
            var p2 = new net.minecraft.core.BlockPos(at.x() + 1, at.y() + 1, at.z());
            directRun(() -> view.updateEntryPosition(p2));
            check(out, "same processor kept", true, sproc == direct(() -> serverPlayer.get().portalProcess()));
            check(out, "server entry updated", new org.domi.furnace.server.block.Pos(p2.getX(), p2.getY(), p2.getZ()), direct(() -> serverPlayer.get().portalProcess().getEntryPosition()));
            check(out, "not expired", false, direct(view::hasExpired));
            directRun(() -> FieldRedirects.set$Entity$portalProcess(sp, null));
            check(out, "cleared on server", null, direct(() -> serverPlayer.get().portalProcess()));
            check(out, "read null after clear", null, direct(() -> FieldRedirects.get$Entity$portalProcess(sp)));
            try {
                direct(view::getPortalTime);
                out.add("stale view should refuse");
            } catch (org.domi.furnace.compat.nms.UnsupportedNmsCall expected) {
                // 그사이 처리기가 없어졌다
            }

            return null;
            });

            // ---- 몹(플레이어 아닌 엔티티): Paper 몸통 setAsInsidePortal 이 처리기를 만들어 필드에 쓴다
            Mob pig = (Mob) EntityType.PIG.create(level, EntitySpawnReason.COMMAND);
            pig.moveTo(at.x() + 2.5, at.y(), at.z() + 0.5, 0.0F, 0.0F);
            if (!on(() -> level.addFreshEntity(pig, SpawnReason.CUSTOM))) throw new IllegalStateException("pig not added");
            onRun(() -> insidePortal(pig, end, p1));
            var pigServer = (Supplier<org.domi.furnace.server.entity.Entity>) () -> Internals.get().entityNow(((CraftEntity) pig.getBukkitEntity()).furnaceHandle(), org.domi.furnace.server.entity.Entity.class);
            check(out, "pig server portal is the end portal", true, on(() -> pigServer.get().portalProcess().portal() instanceof org.domi.furnace.server.block.types.EndPortalBlock));
            check(out, "pig server inside", true, on(() -> pigServer.get().portalProcess().isInsidePortalThisTick()));
            check(out, "pig view entry", p1, on(() -> FieldRedirects.get$Entity$portalProcess(pig).getEntryPosition()));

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
            check(out, "not on cooldown", false, cd.isOnCooldown(new net.minecraft.world.item.ItemStack(Items.ENDER_PEARL)));
            cd.addCooldown(new net.minecraft.world.item.ItemStack(Items.ENDER_PEARL), 20);
            check(out, "api sees cooldown", 20, tp.player().itemCooldown("minecraft:ender_pearl"));
            check(out, "on cooldown", true, cd.isOnCooldown(new net.minecraft.world.item.ItemStack(Items.ENDER_PEARL)));
            check(out, "percent full", 1.0F, cd.getCooldownPercent(new net.minecraft.world.item.ItemStack(Items.ENDER_PEARL), 0.0F));
            int t0 = FieldRedirects.get$ItemCooldowns$tickCount(cd);
            cd.tick();
            check(out, "tickCount advanced", t0 + 1, FieldRedirects.get$ItemCooldowns$tickCount(cd));
            check(out, "percent after a tick", 0.95F, cd.getCooldownPercent(new net.minecraft.world.item.ItemStack(Items.ENDER_PEARL), 0.0F));
            check(out, "cooldowns map", 1, FieldRedirects.get$ItemCooldowns$cooldowns(cd).size());
            cd.removeCooldown(cd.getCooldownGroup(new net.minecraft.world.item.ItemStack(Items.ENDER_PEARL)));
            check(out, "removed", false, cd.isOnCooldown(new net.minecraft.world.item.ItemStack(Items.ENDER_PEARL)));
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
