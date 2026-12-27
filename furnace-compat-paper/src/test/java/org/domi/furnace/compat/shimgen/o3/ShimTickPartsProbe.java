package org.domi.furnace.compat.shimgen.o3;

import static org.domi.furnace.compat.shimgen.o3.ShimChunkEngineProbe.at;
import static org.domi.furnace.compat.shimgen.o3.ShimChunkEngineProbe.call;
import static org.domi.furnace.compat.shimgen.o3.ShimChunkEngineProbe.check;
import static org.domi.furnace.compat.shimgen.o3.ShimChunkEngineProbe.part;
import static org.domi.furnace.compat.shimgen.o3.ShimChunkEngineProbe.refused;
import static org.domi.furnace.compat.shimgen.o3.ShimChunkEngineProbe.waitFor;

import io.papermc.paper.chunk.system.RegionizedPlayerChunkLoader;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import org.bukkit.Bukkit;
import org.bukkit.GameRule;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.craftbukkit.entity.CraftMob;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.EntityType;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.UnsupportedNmsCall;
import org.domi.furnace.test.FurnaceTestServer;

/** 시간 측정 클래스·보는 거리·틱을 나눈 조각 — shim 쪽. {@link ChunkEngineShellTest} 가 따로 된 로더에서 부른다. */
public final class ShimTickPartsProbe {
    private ShimTickPartsProbe() {}

    public static List<String> run() {
        ShimChunkEngineProbe.OUT.clear();
        FurnaceTestServer server = null;
        try {
            server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).multiWorld(true).start();
            Bukkit.setServer(CraftServer.INSTANCE);
            body(server);
        } catch (Throwable t) {
            part("setup", () -> { throw new RuntimeException(t); });
        } finally {
            if (server != null) server.close();
        }
        return List.copyOf(ShimChunkEngineProbe.OUT);
    }

    private static void body(FurnaceTestServer server) throws Exception {
        server.join("Walker");
        server.awaitPlayersTicking();
        ServerLevel level = ((CraftWorld) Bukkit.getWorlds().get(0)).getHandle();
        ServerPlayer player = ((CraftPlayer) Bukkit.getOnlinePlayers().iterator().next()).getHandle();
        ChunkPos here = player.chunkPosition();
        part("timings", () -> at(server, level, here, ShimTickPartsProbe::timings));
        part("loader values", ShimTickPartsProbe::loaderValues);
        part("distances", () -> distances(server, level, player, here));
        part("time", () -> time(server, level));
        part("tick parts", () -> at(server, level, here, () -> tickParts(level, here)));
        part("cloak", () -> cloak(server, level, player, here));
        part("wires", () -> at(server, level, here, () -> wires(level, here)));
        part("redstone helper", () -> at(server, level, here, () -> turbo(level, here)));
    }

    /** 시간 측정이 꺼진 Paper 처럼: 시작·멈춤을 불러도 쌓이는 값이 없고, 기록은 그대로 내보내진다. */
    private static void timings() throws Exception {
        var full = co.aikar.timings.TimingsManager.FULL_SERVER_TICK;
        full.startTiming();
        co.aikar.timings.Timing tick = co.aikar.timings.TimingsManager.TIMINGS_TICK;
        tick.startTiming();
        tick.stopTiming();
        full.stopTiming();
        check("special", true, full.isSpecial());
        check("handler", full, full.getTimingHandler());
        Constructor<?> c = co.aikar.timings.TimingHistory.class.getDeclaredConstructor();
        c.setAccessible(true);
        Object history = c.newInstance();
        String json = ShimChunkEngineProbe.<Object>call(history, history.getClass(), "export", new Class<?>[0]).toString();
        check("history " + json, true, json.contains("tk=0") && json.contains("mp="));
    }

    private static Object field(Class<?> owner, Object self, String name) throws Exception {
        Field f = owner.getDeclaredField(name);
        f.setAccessible(true);
        return f.get(self);
    }

    /** Paper 정적 초기화의 값: 33 단계가 불러오기, 거기에 구조까지 읽는 반경을 더한 것이 만들기. */
    private static void loaderValues() throws Exception {
        Class<?> c = RegionizedPlayerChunkLoader.class;
        check("ticket type", "region_player_ticket", String.valueOf(field(c, null, "REGION_PLAYER_TICKET")).replaceAll(".*\\[|].*", ""));
        check("tick level", 31, field(c, null, "TICK_TICKET_LEVEL"));
        int full = 33;
        check("generated level", full + (int) distance("FULL"), field(c, null, "GENERATED_TICKET_LEVEL"));
        check("loaded level", full + (int) distance("EMPTY"), field(c, null, "LOADED_TICKET_LEVEL"));
    }

    private static Object distance(String status) throws Exception {
        var s = net.minecraft.world.level.chunk.ChunkStatus.byName(status.toLowerCase());
        return net.minecraft.world.level.chunk.ChunkStatus.class.getMethod("getDistance", net.minecraft.world.level.chunk.ChunkStatus.class).invoke(null, s);
    }

    private static void distances(FurnaceTestServer server, ServerLevel level, ServerPlayer player, ChunkPos here) throws Exception {
        var world = level.getViewDistances();
        check("world tick", level.getWorld().getSimulationDistance(), world.tickViewDistance());
        check("world load", level.getWorld().getViewDistance() + 1, world.loadViewDistance());
        check("world loader", level.getWorld().getViewDistance(), level.playerChunkLoader.getAPIViewDistance());
        at(server, level, here, () -> {
            check("player unset", new RegionizedPlayerChunkLoader.ViewDistances(-1, -1, -1), player.getViewDistances());
            check("player follows the world", level.getWorld().getViewDistance(), RegionizedPlayerChunkLoader.getAPIViewDistance(player));
            check("own chunk was sent", true, level.playerChunkLoader.isChunkSent(player, here.x, here.z));
            check("far chunk was not", false, level.playerChunkLoader.isChunkSent(player, here.x + 500, here.z));
            player.setTickViewDistance(3);
            player.setLoadViewDistance(6);
            check("player set", new RegionizedPlayerChunkLoader.ViewDistances(3, 6, -1), player.getViewDistances());
            check("api view, no farther than the server", player.getBukkitEntity().getViewDistance(), RegionizedPlayerChunkLoader.getAPIViewDistance(player));
            refused("too far", IllegalArgumentException.class, () -> player.setTickViewDistance(33));
            player.setLoadViewDistance(-1);
            check("player unset again", -1, player.getViewDistances().loadViewDistance());
        });
    }

    private static void time(FurnaceTestServer server, ServerLevel level) throws Exception {
        level.getWorld().setGameRule(GameRule.DO_DAYLIGHT_CYCLE, true);
        server.onGlobal(() -> {
            part("time", () -> {
                long game = level.getWorld().getGameTime(), day = level.getDayTime();
                call(level, ServerLevel.class, "tickTime", new Class<?>[0]);
                check("game time", game + 1, level.getWorld().getGameTime());
                check("day time", day + 1, level.getDayTime());
                level.getWorld().setGameRule(GameRule.DO_DAYLIGHT_CYCLE, false);
                call(level, ServerLevel.class, "tickTime", new Class<?>[0]);
                check("game time without the cycle", game + 2, level.getWorld().getGameTime());
                check("day time without the cycle", day + 1, level.getDayTime());
                level.getWorld().setGameRule(GameRule.DO_WEATHER_CYCLE, true);
                level.getWorld().setWeatherDuration(100);
                int left = level.getWorld().getWeatherDuration();
                call(level, ServerLevel.class, "advanceWeatherCycle", new Class<?>[0]);
                check("weather", left - 1, level.getWorld().getWeatherDuration());
                check("not ticking", false, level.isHandlingTick());
            });
            return null;
        });
    }

    private static void tickParts(ServerLevel level, ChunkPos here) throws Exception {
        Location at = new Location(level.getWorld(), here.getMinBlockX() + 4.5, 100, here.getMinBlockZ() + 4.5);
        Entity zombie = ((CraftEntity) level.getWorld().spawnEntity(at, EntityType.ZOMBIE)).getHandle();
        var list = org.domi.furnace.compat.nms.gen.FieldRedirects.get$ServerLevel$entityTickList(level);
        check("ticks the zombie", true, list.contains(zombie));
        java.util.Set<Entity> seen = new java.util.HashSet<>();
        list.forEach(seen::add);
        check("lists the zombie", true, seen.contains(zombie));
        list.add(zombie);
        refused("does not stop ticking", UnsupportedNmsCall.class, () -> list.remove(zombie));
        zombie.setLevel(level);
        refused("other level", UnsupportedNmsCall.class, () -> zombie.setLevel(((CraftWorld) new org.bukkit.WorldCreator("other").type(org.bukkit.WorldType.FLAT).createWorld()).getHandle()));
        check("not moving", null, call(zombie, Entity.class, "getMoveVector", new Class<?>[0]));
        var goals = ((net.minecraft.world.entity.Mob) zombie).goalSelector;
        goals.setNewGoalRate(5);
        level.tickCustomSpawners(false, false);

        // 상자를 연 신호 같은 블록 이벤트는 runBlockEvents 가 그 자리에서 처리한다
        BlockPos bell = new BlockPos(here.getMinBlockX() + 2, 100, here.getMinBlockZ() + 2);
        level.getWorld().getBlockAt(bell.getX(), bell.getY(), bell.getZ()).setType(Material.NOTE_BLOCK);
        level.blockEvent(bell, net.minecraft.world.level.block.Blocks.NOTE_BLOCK, 0, 0);
        call(level, ServerLevel.class, "runBlockEvents", new Class<?>[0]);
        ((CraftMob) zombie.getBukkitEntity()).remove();
        check("removed one is not ticked", false, list.contains(zombie));
    }

    private static void cloak(FurnaceTestServer server, ServerLevel level, ServerPlayer player, ChunkPos here) throws Exception {
        at(server, level, here, () -> {
            double x = player.getX();
            cloak(player, x - 4);
            call(player, net.minecraft.world.entity.player.Player.class, "moveCloak", new Class<?>[0]);
            check("cloak before", x - 4, org.domi.furnace.compat.nms.gen.FieldRedirects.get$Player$xCloakO(player));
            check("cloak follows a quarter", x - 3, org.domi.furnace.compat.nms.gen.FieldRedirects.get$Player$xCloak(player));
            cloak(player, x - 40);
            call(player, net.minecraft.world.entity.player.Player.class, "moveCloak", new Class<?>[0]);
            check("cloak jumps when far", x + 10, org.domi.furnace.compat.nms.gen.FieldRedirects.get$Player$xCloak(player));
        });
    }

    /** 플러그인의 PUTFIELD 는 링커가 이 접근자로 바꾼다. */
    private static void cloak(ServerPlayer player, double x) { org.domi.furnace.compat.nms.gen.FieldRedirects.set$Player$xCloak(player, x); }

    /** 레드스톤 가루를 뺀 신호: 돌 하나를 사이에 두지 않은 횃불은 15, 옆 가루는 세지 않는다. */
    private static void wires(ServerLevel level, ChunkPos here) throws Exception {
        CraftWorld w = level.getWorld();
        int x = here.getMinBlockX() + 8, z = here.getMinBlockZ() + 8, y = 120;
        for (int i = -1; i <= 2; i++) w.getBlockAt(x + i, y - 1, z).setType(Material.STONE);
        w.getBlockAt(x + 2, y, z).setType(Material.REDSTONE_BLOCK);
        w.getBlockAt(x, y, z).setType(Material.REDSTONE_WIRE);
        w.getBlockAt(x + 1, y, z).setType(Material.REDSTONE_WIRE);
        var wire = net.minecraft.world.level.block.Blocks.REDSTONE_WIRE;
        check("next to the block", 15, call(wire, wire.getClass(), "calculateTargetStrength", new Class<?>[] {net.minecraft.world.level.Level.class, BlockPos.class},
                level, new BlockPos(x + 1, y, z)));
        check("one wire away", 14, call(wire, wire.getClass(), "calculateTargetStrength", new Class<?>[] {net.minecraft.world.level.Level.class, BlockPos.class},
                level, new BlockPos(x, y, z)));
    }

    /** Paper 의 Eigencraft 도우미를 플러그인이 직접 부르기: 물리 없이 0 으로 만든 가루가 다시 켜지고, 신호원이 사라지면 가루끼리 서로를 붙잡지 않고 모두 꺼진다. */
    private static void turbo(ServerLevel level, ChunkPos here) {
        CraftWorld w = level.getWorld();
        int x = here.getMinBlockX() + 4, z = here.getMinBlockZ() + 4, y = 120;
        for (int i = 0; i <= 6; i++) w.getBlockAt(x + i, y - 1, z).setType(Material.STONE);
        BlockPos source = new BlockPos(x, y, z), first = source.east();
        w.getBlockAt(x, y, z).setType(Material.REDSTONE_BLOCK);
        for (int i = 1; i <= 5; i++) w.getBlockAt(x + i, y, z).setType(Material.REDSTONE_WIRE);
        check("server powers", List.of(15, 14, 13, 12, 11), powers(level, first));
        var wire = (net.minecraft.world.level.block.RedStoneWireBlock) net.minecraft.world.level.block.Blocks.REDSTONE_WIRE;
        var turbo = new com.destroystokyo.paper.util.RedstoneWireTurbo(wire);
        var power = net.minecraft.world.level.block.state.properties.BlockStateProperties.POWER;
        for (int i = 0; i < 5; i++) level.setBlock(first.east(i), level.getBlockState(first.east(i)).setValue(power, 0), 18);
        check("wires off by hand", List.of(0, 0, 0, 0, 0), powers(level, first));
        turbo.updateSurroundingRedstone(level, first, level.getBlockState(first), source);
        check("helper powers the line", List.of(15, 14, 13, 12, 11), powers(level, first));
        w.getBlockAt(x, y, z).setType(Material.STONE, false);
        check("nothing updated yet", List.of(15, 14, 13, 12, 11), powers(level, first));
        turbo.updateSurroundingRedstone(level, first, level.getBlockState(first), source);
        check("helper turns the line off", List.of(0, 0, 0, 0, 0), powers(level, first));
        check("wires signal again afterwards", true, wire.isSignalSource(level.getBlockState(first)));
    }

    private static List<Integer> powers(ServerLevel level, BlockPos first) {
        return java.util.stream.IntStream.range(0, 5).mapToObj(i -> level.getBlockState(first.east(i)).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.POWER)).toList();
    }
}
