package org.domi.furnace.compat.shimgen.o3;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * 습격 보기(2026-12-16) — shim 쪽. {@link RaidShellTest} 가 따로 된 로더(전체 껍데기 jar 가 앞)에 올려 부른다. 서버 습격 하나(마을 종 + 점유 티켓, CraftRaidTest 와 같은 준비)를 두고
 * ServerLevel#getRaidAt·getRaids·isRaided 가 그 습격을 같은 NMS 객체로 비추는지, 읽기(번호·중심·상태·징조·파도 수)와 쓰기(징조·멈춤)가 서버 습격에 닿는지,
 * Paper 몸통(getEnchantOdds·isOver)이 그 값으로 도는지, 서버가 하지 않는 것(번호만으로 찾기·범위 밖 징조)은 거절하는지 본다.
 */
public final class ShimRaidProbe {
    private ShimRaidProbe() {}

    static void check(List<String> out, String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    /** 컴파일 보기에 없는 Paper 몸통(껍데기에만 있다)을 서술자로 부른다(클래스 전체 메서드 목록은 껍데기 밖 형식 때문에 못 연다). */
    static Object call(Object self, Class<?> owner, String name, Class<?> ret, Class<?>[] types, Object... args) {
        try {
            var h = java.lang.invoke.MethodHandles.publicLookup().findVirtual(owner, name, java.lang.invoke.MethodType.methodType(ret, types));
            Object[] all = new Object[args.length + 1];
            all[0] = self;
            System.arraycopy(args, 0, all, 1, args.length);
            return h.invokeWithArguments(all);
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable t) {
            throw new IllegalStateException(t);
        }
    }

    static final Class<?>[] POS = {BlockPos.class};
    static final Class<?>[] NONE = {};

    /** 플러그인이 만든 목록과 습격(12-23): 월드의 목록에는 들어가지 않고, 저장했다 읽어도 값이 같고, 틱은 자기가 돌린다. */
    static void outside(List<String> out, ServerLevel level, net.minecraft.world.entity.raid.Raid worldRaid, org.domi.furnace.server.world.raid.Raid serverRaid) {
        var worldRaids = (net.minecraft.world.entity.raid.Raids) call(level, ServerLevel.class, "getRaids", net.minecraft.world.entity.raid.Raids.class, NONE);
        var saved = worldRaids.save(new net.minecraft.nbt.CompoundTag(), null);
        check(out, "world save raids", 1, saved.getList("Raids", 10).size());
        check(out, "world save id", 41, saved.getList("Raids", 10).getCompound(0).getInt("Id"));

        var mine = new net.minecraft.world.entity.raid.Raid(900, level, new BlockPos(9, -60, 9));
        check(out, "own id", 900, mine.getId());
        check(out, "own center", new BlockPos(9, -60, 9), mine.getCenter());
        check(out, "own active", true, mine.isActive());
        check(out, "own started", false, mine.isStarted());
        call(mine, net.minecraft.world.entity.raid.Raid.class, "setBadOmenLevel", void.class, new Class<?>[]{int.class}, 2);
        check(out, "own omen", 2, call(mine, net.minecraft.world.entity.raid.Raid.class, "getBadOmenLevel", int.class, NONE));
        check(out, "world raid untouched", 3, serverRaid.badOmenLevel());

        var list = new net.minecraft.world.entity.raid.Raids(level);
        check(out, "empty list", null, list.getNearbyRaid(new BlockPos(9, -60, 9), 9216));
        list.furnaceRaidMap().put(900, mine);
        check(out, "own list by id", true, list.get(900) == mine);
        check(out, "own list by position", true, list.getNearbyRaid(new BlockPos(12, -60, 9), 9216) == mine);
        var tag = list.save(new net.minecraft.nbt.CompoundTag(), null);
        check(out, "saved next id", 1, tag.getInt("NextAvailableID"));
        var back = net.minecraft.world.entity.raid.Raids.load(level, tag);
        var loaded = back.get(900);
        check(out, "loaded", true, loaded != null && loaded != mine);
        if (loaded != null) {
            check(out, "loaded omen", 2, call(loaded, net.minecraft.world.entity.raid.Raid.class, "getBadOmenLevel", int.class, NONE));
            check(out, "loaded center", new BlockPos(9, -60, 9), loaded.getCenter());
        }
        check(out, "loaded saves the same", tag, back.save(new net.minecraft.nbt.CompoundTag(), null));
        mine.stop();
        list.tick();
        check(out, "a stopped raid leaves its list on tick", null, list.get(900));
        check(out, "world raid keeps running", false, serverRaid.isStopped());
    }

    public static List<String> run() {
        FurnaceTestServer server = FurnaceTestServer.start();
        List<String> out = new ArrayList<>();
        var spot = new org.domi.furnace.api.world.BlockPos(8, -60, 8);
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            server.join("RaidProbe");
            server.tick(3);
            ServerLevel level = ((CraftWorld) Compat.world("minecraft:overworld")).getHandle();
            org.domi.furnace.server.world.raid.Raid serverRaid = server.onRegion(spot, () -> {
                var lv = server.internals().world().regionizer().ownerOf(0, 0).level();
                lv.setBlock(new Pos(8, -60, 8), org.domi.furnace.server.block.B.defaultState(org.domi.furnace.server.block.B.id("minecraft:bell")), 3);
                lv.poiManager().take(t -> true, (t, p) -> true, new Pos(8, -60, 8), 4);
                var r = new org.domi.furnace.server.world.raid.Raid(41, lv, new Pos(8, -60, 8));
                lv.raids().all().put(41, r);
                return r;
            });
            BlockPos at = new BlockPos(12, -60, 12);
            net.minecraft.world.entity.raid.Raid view = server.onRegion(spot, () -> (net.minecraft.world.entity.raid.Raid) call(level, ServerLevel.class, "getRaidAt", net.minecraft.world.entity.raid.Raid.class, POS, at));
            check(out, "getRaidAt", true, view != null);
            if (view == null) return out;
            try {
                view.isActive();
                out.add("read off the owner thread did not throw");
            } catch (org.domi.furnace.api.concurrent.ThreadOwnershipException expected) {
                // Paper 도 주 스레드 밖에서 습격을 읽으면 잘못이다 — Furnace 는 그 습격을 든 region 스레드에서만
            } catch (RuntimeException other) {
                if (!(other.getCause() instanceof org.domi.furnace.api.concurrent.ThreadOwnershipException)) out.add("off-thread read threw " + other);
            }
            // 목록은 모든 region 에 물어 모으므로 region 스레드 밖에서 읽는다
            var worldMap = level.furnaceRaids().furnaceRaidMap();
            check(out, "world map", java.util.Set.of(41), worldMap.keySet());
            check(out, "world map holds the same object", true, worldMap.get(41) == view);
            server.onRegion(spot, () -> {
                check(out, "same object", true, view == ((net.minecraft.world.entity.raid.Raids) call(level, ServerLevel.class, "getRaids", net.minecraft.world.entity.raid.Raids.class, NONE)).getNearbyRaid(at, 9216));
                check(out, "get(id) after lookup", true, view == ((net.minecraft.world.entity.raid.Raids) call(level, ServerLevel.class, "getRaids", net.minecraft.world.entity.raid.Raids.class, NONE)).get(41));
                check(out, "isRaided", true, call(level, ServerLevel.class, "isRaided", boolean.class, POS, at));
                check(out, "far away", null, call(level, ServerLevel.class, "getRaidAt", net.minecraft.world.entity.raid.Raid.class, POS, new BlockPos(8, -60, 106)));
                check(out, "id", 41, view.getId());
                check(out, "center", new BlockPos(8, -60, 8), view.getCenter());
                check(out, "level", true, view.getLevel() == level);
                check(out, "active", serverRaid.isActive(), view.isActive());
                check(out, "started", serverRaid.isStarted(), view.isStarted());
                check(out, "in progress", true, view.isInProgress());
                check(out, "over", false, call(view, net.minecraft.world.entity.raid.Raid.class, "isOver", boolean.class, NONE));
                check(out, "numGroups", serverRaid.numGroups(), view.numGroups);
                check(out, "raiders alive", serverRaid.getTotalRaidersAlive(), view.getTotalRaidersAlive());
                check(out, "all raiders", 0, view.getAllRaiders().size());
                call(view, net.minecraft.world.entity.raid.Raid.class, "setBadOmenLevel", void.class, new Class<?>[]{int.class}, 3);
                check(out, "server omen", 3, serverRaid.badOmenLevel());
                check(out, "omen", 3, call(view, net.minecraft.world.entity.raid.Raid.class, "getBadOmenLevel", int.class, NONE));
                check(out, "enchant odds (Paper body)", 0.25F, call(view, net.minecraft.world.entity.raid.Raid.class, "getEnchantOdds", float.class, NONE));
                try {
                    call(view, net.minecraft.world.entity.raid.Raid.class, "setBadOmenLevel", void.class, new Class<?>[]{int.class}, 9);
                    out.add("omen 9 accepted");
                } catch (org.domi.furnace.compat.nms.UnsupportedNmsCall expected) {
                    // 서버 습격은 0..5 만 든다
                }
                Object none = ((net.minecraft.world.entity.raid.Raids) call(level, ServerLevel.class, "getRaids", net.minecraft.world.entity.raid.Raids.class, NONE)).get(77);
                if (none != null) out.add("get(77): no such raid, got " + none);
                outside(out, level, view, serverRaid);
                view.stop();
                check(out, "server stopped", true, serverRaid.isStopped());
                check(out, "stopped", true, view.isStopped());
                check(out, "stopped is not over", false, call(view, net.minecraft.world.entity.raid.Raid.class, "isOver", boolean.class, NONE));
                return null;
            });
            check(out, "own raid is not in the world list", false, level.furnaceRaids().furnaceRaidMap().containsKey(900));
        } catch (Throwable t) {
            var w = new java.io.StringWriter();
            t.printStackTrace(new java.io.PrintWriter(w));
            out.add("threw: " + w);
        } finally {
            server.close();
        }
        return out;
    }
}
