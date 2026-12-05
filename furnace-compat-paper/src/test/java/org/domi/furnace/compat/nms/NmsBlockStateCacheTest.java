package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SupportType;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/**
 * 블록 상태 캐시 값(12-05): 바닐라 BlockStateBase.Cache 의 collisionShape·isCollisionShapeFullBlock·isFaceSturdy 를 서버가 바닐라에서 뽑은 표로 준다.
 * 값은 바닐라 1.21.1 그대로(돌: 꽉 찬 충돌·여섯 면 단단함, 아래 반 블록: 아랫면만 단단함·충돌 높이 0.5, 울타리: 충돌 1.5 높이·윗면 가운데 받침).
 * 동적 모양 블록(움직이는 피스톤)은 캐시가 없어 그 칸에 묻는다(서버 블록 동작).
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NmsBlockStateCacheTest {

    FurnaceTestServer server;
    ServerLevel level;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        var tp = server.join("Cache");
        server.tick(2);
        level = ((CraftWorld) Compat.player(tp.player()).getWorld()).getHandle();
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void stoneIsAFullSturdyBlock() {
        var s = Blocks.STONE.defaultBlockState();
        assertArrayEquals(new double[] {0, 0, 0, 1, 1, 1}, s.getCollisionShape(level, BlockPos.ZERO).furnaceBoxes());
        assertTrue(s.isCollisionShapeFullBlock(level, BlockPos.ZERO));
        for (Direction d : Direction.values()) for (SupportType t : SupportType.values()) assertTrue(s.isFaceSturdy(level, BlockPos.ZERO, d, t), d + " " + t);
    }

    @Test
    void bottomSlabIsSturdyOnlyBelow() {
        var s = Blocks.STONE_SLAB.defaultBlockState();   // 바닐라 기본 type=bottom
        assertArrayEquals(new double[] {0, 0, 0, 1, 0.5, 1}, s.getCollisionShape(level, BlockPos.ZERO).furnaceBoxes());
        assertFalse(s.isCollisionShapeFullBlock(level, BlockPos.ZERO));
        assertTrue(s.isFaceSturdy(level, BlockPos.ZERO, Direction.DOWN, SupportType.FULL));
        assertFalse(s.isFaceSturdy(level, BlockPos.ZERO, Direction.UP, SupportType.FULL));
        assertFalse(s.isFaceSturdy(level, BlockPos.ZERO, Direction.NORTH, SupportType.RIGID));
    }

    @Test
    void fenceTopIsACenterSupport() {
        var s = Blocks.OAK_FENCE.defaultBlockState();
        double[] b = s.getCollisionShape(level, BlockPos.ZERO).furnaceBoxes();
        assertEquals(1.5, b[4], 1e-9, "울타리 충돌 높이");
        assertTrue(s.isFaceSturdy(level, BlockPos.ZERO, Direction.UP, SupportType.CENTER));
        assertFalse(s.isFaceSturdy(level, BlockPos.ZERO, Direction.UP, SupportType.FULL));
    }

    @Test
    void dynamicShapeBlocksAskTheWorld() {
        // 동적 모양 블록(움직이는 피스톤)은 캐시가 없어 바닐라처럼 그 칸에 묻는다 — 블록 엔티티가 없으면 빈 충돌·지지 없음
        var s = Blocks.MOVING_PISTON.defaultBlockState();
        assertArrayEquals(new double[0], s.getCollisionShape(level, BlockPos.ZERO).furnaceBoxes());
        assertFalse(s.isCollisionShapeFullBlock(level, BlockPos.ZERO));
        assertFalse(s.isFaceSturdy(level, BlockPos.ZERO, Direction.UP, SupportType.FULL));
        assertFalse(s.isRedstoneConductor(level, BlockPos.ZERO));
    }
}
