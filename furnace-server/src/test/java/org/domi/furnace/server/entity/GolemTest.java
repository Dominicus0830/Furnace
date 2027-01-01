// 골렘: 호박 머리를 올리면 눈 골렘/철 골렘이 만들어지고, 철 골렘은 적대 몹을, 눈 골렘은 눈덩이로 적대 몹을 공격한다.
package org.domi.furnace.server.entity;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.block.Pos;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class GolemTest {

    @BeforeAll
    static void install() {
        org.domi.furnace.server.item.ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    private static void tick(BlockPlacementTest.TestLevel level, int n) {
        for (int t = 0; t < n; t++) {
            for (Entity e : level.entities().tickSnapshot()) {
                e.setOldPosAndRot();
                e.tickCount++;
                e.tick();
            }
        }
    }

    private static long count(BlockPlacementTest.TestLevel level, Class<?> cls) {
        return level.entities().tickSnapshot().stream().filter(cls::isInstance).count();
    }

    @Test
    void snowGolemFromPumpkinAndSnowBlocks() {
        var level = new BlockPlacementTest.TestLevel();
        int snow = B.defaultState(B.id("minecraft:snow_block"));
        level.setBlock(new Pos(3, -60, 3), snow, 3);
        level.setBlock(new Pos(3, -59, 3), snow, 3);
        level.setBlock(new Pos(3, -58, 3), B.defaultState(B.id("minecraft:carved_pumpkin")), 3);
        assertEquals(1, count(level, SnowGolem.class), "눈 골렘이 생겼다");
        assertTrue(B.isAir(level.getBlockState(new Pos(3, -60, 3))), "블록이 사라졌다");
    }

    @Test
    void ironGolemFromTShape() {
        var level = new BlockPlacementTest.TestLevel();
        int iron = B.defaultState(B.id("minecraft:iron_block"));
        level.setBlock(new Pos(3, -60, 3), iron, 3);
        level.setBlock(new Pos(3, -59, 3), iron, 3);
        level.setBlock(new Pos(2, -59, 3), iron, 3);
        level.setBlock(new Pos(4, -59, 3), iron, 3);
        level.setBlock(new Pos(3, -58, 3), B.defaultState(B.id("minecraft:carved_pumpkin")), 3);
        assertEquals(1, count(level, IronGolem.class), "철 골렘이 생겼다");
        var golem = (IronGolem) level.entities().tickSnapshot().stream().filter(e -> e instanceof IronGolem).findFirst().orElseThrow();
        assertTrue(golem.isPlayerCreated());
        assertEquals(100.0F, golem.maxHealth(), 1.0E-6F);
    }

    /** BlockPattern.find 는 모든 방향을 본다: 뒤집은 눈 골렘. 골렘은 모양의 맨 아래(여기서는 맨 위) 칸에 생긴다. */
    @Test
    void upsideDownSnowGolem() {
        var level = new BlockPlacementTest.TestLevel();
        int snow = B.defaultState(B.id("minecraft:snow_block"));
        level.setBlock(new Pos(3, -59, 3), snow, 3);
        level.setBlock(new Pos(3, -58, 3), snow, 3);
        level.setBlock(new Pos(3, -60, 3), B.defaultState(B.id("minecraft:carved_pumpkin")), 3);
        var golem = level.entities().tickSnapshot().stream().filter(e -> e instanceof SnowGolem).findFirst().orElseThrow();
        assertEquals(-58 + 0.05, golem.y(), 1.0E-6);
        for (int y = -60; y <= -58; y++) assertTrue(B.isAir(level.getBlockState(new Pos(3, y, 3))), "y=" + y);
    }

    /** 땅에 눕혀 쌓은 철 골렘도 만들어진다. */
    @Test
    void flatIronGolem() {
        var level = new BlockPlacementTest.TestLevel();
        int iron = B.defaultState(B.id("minecraft:iron_block"));
        Pos[] body = {new Pos(3, -60, 2), new Pos(3, -60, 3), new Pos(2, -60, 3), new Pos(4, -60, 3)};
        for (Pos p : body) level.setBlock(p, iron, 3);
        level.setBlock(new Pos(3, -60, 4), B.defaultState(B.id("minecraft:carved_pumpkin")), 3);
        assertEquals(1, count(level, IronGolem.class));
        for (Pos p : body) assertTrue(B.isAir(level.getBlockState(p)), p.toString());
    }

    /** 위더: 눕힌 틀도 맞는다. 바로 선 틀의 yaw 는 바닐라처럼 앞 방향 축으로 정한다(줄이 x 축이면 앞은 z 축이라 90). */
    @Test
    void witherInAnyOrientation() {
        int soul = B.defaultState(B.id("minecraft:soul_sand")), skull = B.defaultState(B.id("minecraft:wither_skeleton_skull"));
        for (boolean flat : new boolean[] {false, true}) {
            var level = new BlockPlacementTest.TestLevel();
            java.util.function.IntFunction<Pos> row = r -> flat ? new Pos(10, -60, 3 + r) : new Pos(10, -58 - r, 3);
            level.setBlock(row.apply(2), soul, 3);
            for (int dx = -1; dx <= 1; dx++) {
                level.setBlock(row.apply(1).offset(dx, 0, 0), soul, 3);
                level.setBlock(row.apply(0).offset(dx, 0, 0), skull, 3);
            }
            org.domi.furnace.server.block.types.WitherSkullBlock.checkSpawn(level, row.apply(0));
            var wither = level.entities().tickSnapshot().stream().filter(e -> e instanceof WitherBoss).findFirst().orElseThrow();
            assertEquals(row.apply(2).y() + 0.55, wither.y(), 1.0E-6, "flat=" + flat);
            assertEquals(90.0F, wither.yRot(), 1.0E-6F, "flat=" + flat);
            assertTrue(B.isAir(level.getBlockState(row.apply(2))), "flat=" + flat);
        }
    }

    /** 소환이 취소되면(EntitySpawnEvent) 쌓은 블록이 그대로 남는다(Paper 는 엔티티를 먼저 넣고 나서 블록을 지운다). */
    @Test
    void blocksStayWhenTheSpawnIsCancelled() {
        var level = new BlockPlacementTest.TestLevel() {
            @Override public boolean addFreshEntity(Entity e) { return !(e instanceof SnowGolem) && !(e instanceof WitherBoss) && super.addFreshEntity(e); }
        };
        int snow = B.defaultState(B.id("minecraft:snow_block")), soul = B.defaultState(B.id("minecraft:soul_sand"));
        level.setBlock(new Pos(3, -60, 3), snow, 3);
        level.setBlock(new Pos(3, -59, 3), snow, 3);
        level.setBlock(new Pos(3, -58, 3), B.defaultState(B.id("minecraft:carved_pumpkin")), 3);
        assertEquals(snow, level.getBlockState(new Pos(3, -60, 3)));
        assertTrue(B.is(level.getBlockState(new Pos(3, -58, 3)), "minecraft:carved_pumpkin"));
        level.setBlock(new Pos(10, -60, 3), soul, 3);
        for (int x = 9; x <= 11; x++) level.setBlock(new Pos(x, -59, 3), soul, 3);
        for (int x = 9; x <= 11; x++) level.setBlock(new Pos(x, -58, 3), B.defaultState(B.id("minecraft:wither_skeleton_skull")), 3);
        assertEquals(soul, level.getBlockState(new Pos(10, -60, 3)));
        assertTrue(B.is(level.getBlockState(new Pos(11, -58, 3)), "minecraft:wither_skeleton_skull"));
        assertEquals(0, count(level, SnowGolem.class) + count(level, WitherBoss.class));
    }

    @Test
    void ironGolemAttacksZombieAndSnowGolemThrowsSnowballs() {
        var level = new BlockPlacementTest.TestLevel();
        var golem = new IronGolem(level, level.nextEntityId());
        golem.moveTo(0.5, -60, 0.5, 0, 0);
        level.addFreshEntity(golem);
        var zombie = new Zombie(level, level.nextEntityId());
        zombie.moveTo(3.5, -60, 0.5, 0, 0);
        level.addFreshEntity(zombie);
        // 엔티티 번호(전역 카운터)의 홀짝에 따라 목표 갱신 박자가 달라 추격이 늦을 수 있어 넉넉히 기다린다.
        for (int t = 0; t < 1500 && zombie.isAlive(); t++) tick(level, 1);
        assertFalse(zombie.isAlive(), "철 골렘이 좀비를 잡았다");
        var snow = new SnowGolem(level, level.nextEntityId());
        snow.moveTo(0.5, -60, 5.5, 0, 0);
        level.addFreshEntity(snow);
        var z2 = new Zombie(level, level.nextEntityId());
        z2.moveTo(5.5, -60, 5.5, 0, 0);
        level.addFreshEntity(z2);
        boolean sawSnowball = false;
        for (int t = 0; t < 300 && !sawSnowball; t++) {
            tick(level, 1);
            sawSnowball = count(level, Snowball.class) > 0;
        }
        assertTrue(sawSnowball, "눈덩이를 던졌다");
    }
}
