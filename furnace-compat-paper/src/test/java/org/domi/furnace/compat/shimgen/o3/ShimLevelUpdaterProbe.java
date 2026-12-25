package org.domi.furnace.compat.shimgen.o3;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.border.BorderChangeListener;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.saveddata.maps.MapId;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.MapMeta;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;

/** 이웃 갱신기·세계 경계 듣는 이·지도 든 사람 목록(2026-12-22) — shim 쪽. {@link LevelUpdaterShellTest} 가 따로 된 로더(전체 껍데기 jar 가 앞)에 올려 부른다. */
public final class ShimLevelUpdaterProbe {

    private static final List<String> OUT = new ArrayList<>();
    /** 클라이언트에만 알리고 이웃·모양 갱신은 하지 않는 놓기. */
    private static final int QUIET = 2 | 16;

    private ShimLevelUpdaterProbe() {}

    private static void check(String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) OUT.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    public static List<String> run() {
        OUT.clear();
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).start()) {
            Bukkit.setServer(CraftServer.INSTANCE);
            body(server);
        } catch (Throwable t) {
            var sw = new java.io.StringWriter();
            t.printStackTrace(new java.io.PrintWriter(sw));
            OUT.add("threw: " + sw);
        }
        return List.copyOf(OUT);
    }

    /** 얇은 컴파일 틀에 없는 Paper 멤버를 부른다. */
    private static Object go(Object self, Class<?> owner, String name, Class<?>[] types, Object... args) throws Exception {
        Method m = owner.getDeclaredMethod(name, types);
        m.setAccessible(true);
        try {
            return m.invoke(self, args);
        } catch (InvocationTargetException e) {
            throw new IllegalStateException(name + ": " + e.getCause(), e.getCause());
        }
    }

    private interface Body {
        void run() throws Exception;
    }

    /** 그 칸의 주인 스레드에서. */
    private static void at(FurnaceTestServer server, ServerLevel level, BlockPos pos, Body body) throws Exception {
        CompletableFuture<Void> done = new CompletableFuture<>();
        level.getWorld().furnaceHandle().scheduler(new org.domi.furnace.api.world.BlockPos(pos.getX(), pos.getY(), pos.getZ())).execute(() -> {
            try {
                body.run();
                done.complete(null);
            } catch (Throwable t) {
                done.completeExceptionally(t);
            }
        });
        for (int i = 0; i < 200 && !done.isDone(); i++) {
            server.tick(1);
            Thread.sleep(5);
        }
        done.get(10, TimeUnit.SECONDS);
    }

    private static void body(FurnaceTestServer server) throws Exception {
        var joined = server.join("Updater");
        server.tick(5);
        CraftPlayer player = (CraftPlayer) Compat.player(joined.player());
        CraftWorld world = (CraftWorld) player.getWorld();
        ServerLevel level = world.getHandle();
        BlockPos base = new BlockPos((player.getHandle().chunkPosition().x << 4) + 7, 150, (player.getHandle().chunkPosition().z << 4) + 7);
        at(server, level, base, () -> neighbors(level, base));
        border(world, level);
        maps(server, player, level);
    }

    private static boolean has(BlockState s, String property) { return s.toString().contains(property); }

    private static void neighbors(ServerLevel level, BlockPos pos) throws Exception {
        Block source = Blocks.REDSTONE_BLOCK;
        Class<?> way = net.minecraft.world.level.redstone.Orientation.class;
        Class<?>[] three = {BlockPos.class, Block.class, way};
        level.setBlock(pos.east(), Blocks.REDSTONE_LAMP.defaultBlockState(), QUIET);
        level.setBlock(pos.west(), Blocks.REDSTONE_LAMP.defaultBlockState(), QUIET);
        level.setBlock(pos, source.defaultBlockState(), QUIET);
        check("a quiet change lights nothing", false, has(level.getBlockState(pos.east()), "lit=true"));
        go(level, ServerLevel.class, "updateNeighborsAtExceptFromFacing", new Class<?>[] {BlockPos.class, Block.class, Direction.class, way}, pos, source, Direction.EAST, null);
        check("neighbor updated", true, has(level.getBlockState(pos.west()), "lit=true"));
        check("skipped direction", false, has(level.getBlockState(pos.east()), "lit=true"));
        go(level, ServerLevel.class, "neighborChanged", three, pos.east(), source, null);
        check("one neighbor", true, has(level.getBlockState(pos.east()), "lit=true"));

        BlockPos up = pos.above(3);
        level.setBlock(up.east(), Blocks.REDSTONE_LAMP.defaultBlockState(), QUIET);
        level.setBlock(up, source.defaultBlockState(), QUIET);
        go(level, ServerLevel.class, "neighborChanged", new Class<?>[] {BlockState.class, BlockPos.class, Block.class, way, boolean.class},
                level.getBlockState(up.east()), up.east(), source, null, false);
        check("one neighbor with its state", true, has(level.getBlockState(up.east()), "lit=true"));

        BlockPos fence = pos.above(6);
        level.setBlock(fence, Blocks.OAK_FENCE.defaultBlockState(), QUIET);
        level.setBlock(fence.north(), Blocks.STONE.defaultBlockState(), QUIET);
        check("fence alone", true, has(level.getBlockState(fence), "north=false"));
        go(level, net.minecraft.world.level.Level.class, "neighborShapeChanged", new Class<?>[] {Direction.class, BlockPos.class, BlockPos.class, BlockState.class, int.class, int.class},
                Direction.NORTH, fence, fence.north(), level.getBlockState(fence.north()), 3, 512);
        check("shape updated", true, has(level.getBlockState(fence), "north=true"));
    }

    private static void border(CraftWorld world, ServerLevel level) throws Exception {
        List<String> seen = new ArrayList<>();
        WorldBorder border = level.getWorldBorder();
        BorderChangeListener l = new BorderChangeListener() {
            @Override public void onBorderSizeSet(WorldBorder b, double size) { seen.add("size " + size + (b == border)); }

            @Override public void onBorderSizeLerping(WorldBorder b, double from, double to, long time) { seen.add("lerp " + from + " " + to + " " + time); }

            @Override public void onBorderCenterSet(WorldBorder b, double x, double z) { seen.add("center " + x + " " + z); }

            @Override public void onBorderSetWarningTime(WorldBorder b, int time) { seen.add("time " + time); }

            @Override public void onBorderSetWarningBlocks(WorldBorder b, int blocks) { seen.add("blocks " + blocks); }

            @Override public void onBorderSetDamagePerBlock(WorldBorder b, double damage) { seen.add("damage " + damage); }

            @Override public void onBorderSetDamageSafeZOne(WorldBorder b, double zone) { seen.add("zone " + zone); }
        };
        border.addListener(l);
        border.addListener(l);
        check("one listener", List.of(l), go(border, WorldBorder.class, "getListeners", new Class<?>[0]));
        border.setCenter(3, 4);
        border.setSize(5000);
        border.lerpSizeBetween(5000, 6000, 60_000);
        border.setWarningTime(9);
        border.setDamagePerBlock(0.5);
        world.getWorldBorder().setWarningDistance(8);
        world.getWorldBorder().setDamageBuffer(6);
        check("told in order", List.of("center 3.0 4.0", "size 5000.0true", "lerp 5000.0 6000.0 60000", "time 9", "damage 0.5", "blocks 8", "zone 6.0"), List.copyOf(seen));
        seen.clear();
        go(border, WorldBorder.class, "removeListener", new Class<?>[] {BorderChangeListener.class}, l);
        border.setSize(4000);
        check("removed", List.of(), seen);

        WorldBorder free = new WorldBorder();
        free.addListener(l);
        free.setWarningBlocks(2);
        check("a border of no world", List.of("blocks 2"), List.copyOf(seen));
    }

    private static void maps(FurnaceTestServer server, CraftPlayer player, ServerLevel level) throws Exception {
        ServerPlayer handle = player.getHandle();
        var view = Bukkit.createMap(player.getWorld());
        ItemStack item = new ItemStack(Material.FILLED_MAP);
        MapMeta meta = (MapMeta) item.getItemMeta();
        meta.setMapView(view);
        item.setItemMeta(meta);
        var data = level.getMapData(new MapId(view.getId()));
        check("nobody yet", true, data.carriedBy.isEmpty() && data.carriedByPlayers.isEmpty());
        at(server, level, handle.blockPosition(), () -> player.getInventory().setItemInMainHand(item));
        server.tick(5);
        check("one holder", 1, data.carriedBy.size());
        var held = data.carriedByPlayers.get(handle);
        check("the player", handle, held == null ? null : held.player);
        check("same object", true, held == data.carriedBy.get(0) && held == data.carriedBy.iterator().next());
        at(server, level, handle.blockPosition(), () -> check("getHoldingPlayer", true, data.getHoldingPlayer(handle) == held));
    }
}
