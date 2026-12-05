package org.domi.furnace.compat.nms.port;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.domi.furnace.compat.nms.port.gen.BlockPorts;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.server.block.BlockBehaviors;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/**
 * 이식 다리 블록 4차 줄(2026-12-05): 호환 스텁으로 부른 값이 서버 몸통을 직접 부른 값(그리고 바닐라 식)과 같은가.
 * 상태만 보는 줄·난수 한 번 쓰는 줄·월드를 읽는 줄 하나씩.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PortBridgeBlockFourthTest {

    FurnaceTestServer server;
    ServerLevel level;
    int baseX, baseZ;
    static final int Y = 150;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        TestPlayer tp = server.join("BlockPorter");
        server.tick(3);
        var loc = tp.player().location();
        baseX = Math.floorDiv((int) Math.floor(loc.x()), 16) * 16;
        baseZ = Math.floorDiv((int) Math.floor(loc.z()), 16) * 16;
        level = ((CraftWorld) Compat.player(tp.player()).getWorld()).getHandle();
        server.execute("forceload add " + baseX + " " + baseZ + " " + (baseX + 15) + " " + (baseZ + 15));
        server.execute("gamerule randomTickSpeed 0");
        server.tick(5);
    }

    @AfterAll
    void stop() { server.close(); }

    <T> T on(BlockPos p, Supplier<T> task) { return server.onRegion(new org.domi.furnace.api.world.BlockPos(p.getX(), p.getY(), p.getZ()), task); }

    static BlockState named(String block, String... props) {
        var b = org.domi.furnace.server.block.Blocks.get();
        int s = b.defaultState(block);
        for (int i = 0; i < props.length; i += 2) s = b.prop(props[i]).with(s, props[i + 1]);
        return Block.stateById(s);
    }

    @Test
    void pureStaticLinesGiveTheVanillaValues() {
        for (int bites = 0; bites <= 6; bites++) assertEquals((7 - bites) * 2, BlockPorts.CakeBlock$getOutputSignal(bites), "bites " + bites);
        for (int note = 0; note <= 24; note++) {
            assertEquals((float) Math.pow(2.0D, (double) (note - 12) / 12.0D), BlockPorts.NoteBlock$getPitchFromNote(note), "note " + note);
        }
        assertTrue(BlockPorts.BuddingAmethystBlock$canClusterGrowAtState(Blocks.AIR.defaultBlockState()));
        assertTrue(BlockPorts.BuddingAmethystBlock$canClusterGrowAtState(named("minecraft:water", "level", "0")));
        assertFalse(BlockPorts.BuddingAmethystBlock$canClusterGrowAtState(named("minecraft:water", "level", "3")));
        assertFalse(BlockPorts.BuddingAmethystBlock$canClusterGrowAtState(Blocks.STONE.defaultBlockState()));
    }

    @Test
    void leavesDecayAndRandomTickFollowDistanceAndPersistence() {
        for (int d = 1; d <= 7; d++) {
            for (String persistent : new String[] {"true", "false"}) {
                BlockState s = named("minecraft:oak_leaves", "distance", String.valueOf(d), "persistent", persistent);
                boolean want = d == 7 && persistent.equals("false");
                assertEquals(want, BlockPorts.LeavesBlock$decaying(Blocks.OAK_LEAVES, s), "decaying " + d + persistent);
                assertEquals(want, BlockPorts.LeavesBlock$isRandomlyTicking(Blocks.OAK_LEAVES, s), "ticking " + d + persistent);
            }
        }
    }

    @Test
    void bonemealSuccessDrawsTheSameRandomAsTheServer() {
        BlockPos p = new BlockPos(baseX + 3, Y, baseZ + 3);
        var a = net.minecraft.util.RandomSource.create(20261205L);
        var b = org.domi.furnace.server.block.RandomSource.create(20261205L);
        for (int i = 0; i < 50; i++) {
            boolean via = on(p, () -> BlockPorts.FungusBlock$isBonemealSuccess(Blocks.CRIMSON_FUNGUS, level, a, p, Blocks.CRIMSON_FUNGUS.defaultBlockState()));
            boolean direct = on(p, () -> {
                int s = org.domi.furnace.server.block.Blocks.get().defaultState("minecraft:crimson_fungus");
                var lv = server.internals().world().regionizer().ownerOf(p.getX() >> 4, p.getZ() >> 4).level();
                return BlockBehaviors.of(s) instanceof org.domi.furnace.server.block.types.FungusBlock f
                        && f.isBonemealSuccess(lv, b, new Pos(p.getX(), p.getY(), p.getZ()), s);
            });
            assertEquals(direct, via, "step " + i);
        }
        assertEquals(b.nextLong(), a.nextLong(), "both sides drew the same number of values");
    }

    @Test
    void scaffoldingDistanceReadsTheWorld() {
        BlockPos p = new BlockPos(baseX + 5, Y, baseZ + 5);
        server.onRegion(new org.domi.furnace.api.world.BlockPos(p.getX(), p.getY(), p.getZ()), () -> {
            level.setBlock(p.below(), Blocks.STONE.defaultBlockState(), 2 | 16);
            level.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16);
            return null;
        });
        assertEquals(0, on(p, () -> BlockPorts.ScaffoldingBlock$getDistance(level, p)), "sturdy block below");
        server.onRegion(new org.domi.furnace.api.world.BlockPos(p.getX(), p.getY(), p.getZ()), () -> {
            level.setBlock(p.below(), Blocks.AIR.defaultBlockState(), 2 | 16);
            return null;
        });
        assertEquals(7, on(p, () -> BlockPorts.ScaffoldingBlock$getDistance(level, p)), "nothing around");
    }

    @Test
    void stateOnlyLinesFollowTheBlockKind() {
        assertTrue(BlockPorts.StairBlock$isStairs(named("minecraft:oak_stairs")));
        assertFalse(BlockPorts.StairBlock$isStairs(Blocks.STONE.defaultBlockState()));
        assertTrue(BlockPorts.DiodeBlock$isDiode(named("minecraft:repeater")));
        assertFalse(BlockPorts.DiodeBlock$isDiode(Blocks.STONE.defaultBlockState()));
        assertTrue(BlockPorts.BaseRailBlock$isRail$2(named("minecraft:rail")));
        assertFalse(BlockPorts.BaseRailBlock$isRail$2(Blocks.STONE.defaultBlockState()));
        assertTrue(BlockPorts.AbstractCandleBlock$isLit(named("minecraft:candle", "lit", "true")));
        assertFalse(BlockPorts.AbstractCandleBlock$isLit(named("minecraft:candle", "lit", "false")));
        assertTrue(BlockPorts.FallingBlock$isFree(Blocks.AIR.defaultBlockState()));
        assertFalse(BlockPorts.FallingBlock$isFree(Blocks.STONE.defaultBlockState()));
    }
}
