package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.block.CraftBlockStates;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.craftbukkit.event.CraftEventFactory;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.block.BlockFadeEvent;
import org.bukkit.event.block.BlockFormEvent;
import org.bukkit.event.block.BlockGrowEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockRedstoneEvent;
import org.bukkit.event.block.BlockSpreadEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.plugin.RegisteredListener;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/**
 * 12-05 블록 변화 이벤트 공장(Paper CraftEventFactory — NMS 블록 몸통이 부른다)과 CraftBlockStates 사본. 참값은 Paper 동작:
 * 자람·생김·퍼짐은 취소되지 않았을 때만 서버 칸이 바뀌고, 사라짐·레드스톤·불붙음은 이벤트만 부르고 돌려준다. 칸 값은 서버 쪽을 읽는다.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NmsBlockChangeEventsTest {

    FurnaceTestServer server;
    TestPlayer tp;
    ServerLevel level;
    ServerPlayer player;
    int cx, cz, baseY;

    @BeforeAll
    void start() throws Exception {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        tp = server.join("Changer");
        server.tick(3);
        server.awaitPlayersTicking();
        var loc = tp.player().location();
        cx = Math.floorDiv((int) Math.floor(loc.x()), 16);
        cz = Math.floorDiv((int) Math.floor(loc.z()), 16);
        baseY = (int) Math.floor(loc.y()) + 20;
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) server.loadChunk(cx + dx, cz + dz);
        server.tick(2);
        CraftPlayer cp = (CraftPlayer) Compat.player(tp.player());
        player = cp.getHandle();
        level = ((CraftWorld) cp.getWorld()).getHandle();
    }

    @AfterAll
    void stop() { server.close(); }

    <T> T on(BlockPos p, Supplier<T> task) { return server.onRegion(new org.domi.furnace.api.world.BlockPos(p.getX(), p.getY(), p.getZ()), task); }

    String serverBlock(BlockPos p) {
        return on(p, () -> tp.player().world().block(new org.domi.furnace.api.world.BlockPos(p.getX(), p.getY(), p.getZ())).data().toString());
    }

    void set(BlockPos p, net.minecraft.world.level.block.state.BlockState s) { on(p, () -> level.setBlock(p, s, 3)); }

    /** 그 이벤트를 받아 적고, y 가 cancelY 인 칸이면 취소하는 처리기. */
    <E extends Event> List<E> listen(HandlerList handlers, Class<E> type, int cancelY, List<Runnable> undo) {
        List<E> seen = new ArrayList<>();
        var rl = new RegisteredListener(new org.bukkit.event.Listener() {}, (l, e) -> {
            if (!type.isInstance(e)) return;
            E ev = type.cast(e);
            seen.add(ev);
            if (ev instanceof org.bukkit.event.block.BlockEvent be && be.getBlock().getY() == cancelY && ev instanceof org.bukkit.event.Cancellable c) c.setCancelled(true);
        }, EventPriority.NORMAL, NmsBlockPlaceTest.fakePlugin(), false);
        handlers.register(rl);
        undo.add(() -> handlers.unregister(rl));
        return seen;
    }

    @Test
    void growFormAndSpreadPlaceOnlyWhenNotCancelled() {
        List<Runnable> undo = new ArrayList<>();
        BlockPos p = new BlockPos(cx * 16 + 3, baseY, cz * 16 + 3);
        try {
            var grow = listen(BlockGrowEvent.getHandlerList(), BlockGrowEvent.class, baseY + 1, undo);
            var form = listen(BlockFormEvent.getHandlerList(), BlockFormEvent.class, baseY + 1, undo);
            var spread = listen(BlockSpreadEvent.getHandlerList(), BlockSpreadEvent.class, baseY + 1, undo);
            for (BlockPos q : List.of(p, p.above(), p.east(), p.east().above(), p.south(), p.south().above())) set(q, Blocks.AIR.defaultBlockState());

            assertTrue(on(p, () -> CraftEventFactory.handleBlockGrowEvent(level, p, Blocks.GOLD_BLOCK.defaultBlockState())));
            assertFalse(on(p, () -> CraftEventFactory.handleBlockGrowEvent(level, p.above(), Blocks.GOLD_BLOCK.defaultBlockState())));
            assertEquals(2, grow.size());
            assertEquals(Material.GOLD_BLOCK, grow.get(0).getNewState().getType());
            assertTrue(serverBlock(p).contains("gold_block"), serverBlock(p));
            assertTrue(serverBlock(p.above()).contains("air"), "취소된 자람은 칸을 바꾸지 않는다: " + serverBlock(p.above()));

            BlockPos f = p.east();
            assertTrue(on(f, () -> CraftEventFactory.handleBlockFormEvent(level, f, Blocks.SNOW.defaultBlockState())));
            assertFalse(on(f, () -> CraftEventFactory.handleBlockFormEvent(level, f.above(), Blocks.SNOW.defaultBlockState())));
            assertEquals(2, form.size());
            assertTrue(serverBlock(f).contains("snow"), serverBlock(f));
            assertTrue(serverBlock(f.above()).contains("air"), serverBlock(f.above()));
            var cow = net.minecraft.world.entity.EntityType.COW.create(level, EntitySpawnReason.COMMAND);
            set(f, Blocks.AIR.defaultBlockState());
            assertTrue(on(f, () -> CraftEventFactory.handleBlockFormEvent(level, f, Blocks.SNOW.defaultBlockState(), cow)));
            assertEquals(cow.getBukkitEntity().getUniqueId(), org.junit.jupiter.api.Assertions.assertInstanceOf(org.bukkit.event.block.EntityBlockFormEvent.class, form.get(2)).getEntity().getUniqueId());
            assertTrue(serverBlock(f).contains("snow"), serverBlock(f));

            BlockPos t = p.south();
            assertTrue(on(t, () -> CraftEventFactory.handleBlockSpreadEvent(level, p, t, Blocks.MYCELIUM.defaultBlockState())));
            assertEquals(p.getX(), spread.get(0).getSource().getX());
            assertEquals(p.getZ(), spread.get(0).getSource().getZ());
            assertTrue(serverBlock(t).contains("mycelium"), serverBlock(t));
            assertFalse(on(t, () -> CraftEventFactory.handleBlockSpreadEvent(level, p, t.above(), Blocks.MYCELIUM.defaultBlockState())));
            assertTrue(serverBlock(t.above()).contains("air"), serverBlock(t.above()));
        } finally {
            undo.forEach(Runnable::run);
        }
    }

    @Test
    void fadeRedstoneIgniteAndEntityChangeOnlyCallTheEvent() {
        List<Runnable> undo = new ArrayList<>();
        BlockPos p = new BlockPos(cx * 16 + 6, baseY, cz * 16 + 6);
        try {
            var fade = listen(BlockFadeEvent.getHandlerList(), BlockFadeEvent.class, Integer.MIN_VALUE, undo);
            var change = listen(EntityChangeBlockEvent.getHandlerList(), EntityChangeBlockEvent.class, Integer.MIN_VALUE, undo);
            set(p, Blocks.ICE.defaultBlockState());
            BlockFadeEvent e = on(p, () -> CraftEventFactory.callBlockFadeEvent(level, p, Blocks.WATER.defaultBlockState()));
            assertSame(e, fade.get(0));
            assertEquals(Material.WATER, e.getNewState().getType());
            assertEquals(Material.ICE, on(p, () -> e.getBlock().getType()));
            assertTrue(serverBlock(p).contains("ice"), "사라짐 이벤트는 칸을 바꾸지 않는다(부른 쪽 몫)");

            BlockRedstoneEvent r = on(p, () -> CraftEventFactory.callRedstoneChange(level, p, 3, 12));
            assertEquals(3, r.getOldCurrent());
            assertEquals(12, r.getNewCurrent());

            BlockPos lava = p.east();
            set(lava, Blocks.LAVA.defaultBlockState());
            BlockIgniteEvent byLava = on(p, () -> CraftEventFactory.callBlockIgniteEvent(level, p.above(), lava));
            assertEquals(BlockIgniteEvent.IgniteCause.LAVA, byLava.getCause());
            assertEquals(Material.LAVA, on(p, () -> byLava.getIgnitingBlock().getType()));
            BlockIgniteEvent byPlayer = on(p, () -> CraftEventFactory.callBlockIgniteEvent(level, p.above(), player));
            assertEquals(BlockIgniteEvent.IgniteCause.FLINT_AND_STEEL, byPlayer.getCause());
            assertSame(player.getBukkitEntity(), byPlayer.getIgnitingEntity());

            assertTrue(on(p, () -> CraftEventFactory.callEntityChangeBlockEvent(player, p, Blocks.STONE.defaultBlockState())));
            assertFalse(on(p, () -> CraftEventFactory.callEntityChangeBlockEvent(player, p, Blocks.STONE.defaultBlockState(), true)));
            assertEquals(Material.STONE, change.get(0).getTo());
            assertSame(player.getBukkitEntity(), change.get(0).getEntity());
            assertTrue(serverBlock(p).contains("ice"), "엔티티 칸 바꿈 이벤트도 칸을 바꾸지 않는다");

            var snap = on(p, () -> CraftBlockStates.getBlockState(level, p, 2));
            assertEquals(Material.ICE, on(p, snap::getType));
            assertEquals(2, snap.getFlag());
        } finally {
            undo.forEach(Runnable::run);
        }
    }
}
