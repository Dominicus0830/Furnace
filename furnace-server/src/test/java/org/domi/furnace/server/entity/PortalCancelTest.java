// 포털 이벤트 취소(이벤트 취소 계약, docs/api/event-cancel-contract.md): EntityPortalEvent·PortalCreateEvent 를 취소하면 상태가 그대로다.
// 서버 차원 이동 경로는 대역(DimensionTravel)으로 갈아 끼워 "넘어가려 했는가"만 센다. 구독자가 없을 때(허용)와 짝으로 본다.
package org.domi.furnace.server.entity;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Dir;
import org.domi.furnace.server.block.LevelServices;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.types.NetherPortalBlock;
import org.domi.furnace.server.block.types.PortalShape;
import org.domi.furnace.server.plugin.GameEvents;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class PortalCancelTest {

    @BeforeAll
    static void install() {
        org.domi.furnace.server.item.ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    /** 넘어가려는 횟수만 센다. */
    static final class CountingTravel implements LevelServices.DimensionTravel {
        final AtomicInteger travels = new AtomicInteger();
        @Override public boolean isLevelEnabled(String dimension) { return true; }
        @Override public void travel(PortalTravel plan, BiConsumer<ChunkLevel, DimensionTransition> arrive) { travels.incrementAndGet(); }
        @Override public void runAtSource(int blockX, int blockZ, Consumer<ChunkLevel> task) { task.accept(null); }
    }

    private static int portalX() { return B.prop("axis").with(B.defaultState("minecraft:nether_portal"), "x"); }

    private static int walkPigIntoPortal(boolean allow, CountingTravel travel, int[] asked) {
        var over = new DimensionTestLevel(NetherPortalBlock.OVERWORLD);
        var nether = new DimensionTestLevel(NetherPortalBlock.NETHER);
        nether.type = NetherPortalTravelTest.TEST_NETHER;
        DimensionTestLevel.link(over, nether);
        over.travel = travel;
        over.events = new GameEvents() {
            @Override public boolean entityPortal(Entity e, String toDimension, int cause) {
                asked[0]++;
                assertEquals(NetherPortalBlock.NETHER, toDimension);
                assertEquals(GameEvents.PORTAL_NETHER, cause);
                return allow;
            }
        };
        over.setBlock(new Pos(16, -60, 0), portalX(), 18);
        over.setBlock(new Pos(16, -59, 0), portalX(), 18);
        Pig pig = new Pig(over, over.nextEntityId());
        pig.goalSelector().removeAllGoals(g -> true);   // 걸어 다니지 않게(목표를 비운다 — 바닐라 NoAI 몹은 move 하지 않아 포털에 들어가지 못한다)
        pig.moveTo(16.5, -60.0, 0.5, 30.0F, 0.0F);
        over.addFreshEntity(pig);
        over.tickEntities(3);
        assertFalse(pig.isRemoved() && !allow, "취소했으면 돼지는 그대로");
        return travel.travels.get();
    }

    @Test
    void entityPortalCancelStopsTheTravel() {
        var travel = new CountingTravel();
        int[] asked = {0};
        assertEquals(0, walkPigIntoPortal(false, travel, asked), "취소하면 차원 이동을 시작하지 않는다");
        assertTrue(asked[0] >= 1, "이벤트는 불렸다");
    }

    @Test
    void entityPortalAllowedStartsTheTravel() {
        var travel = new CountingTravel();
        int[] asked = {0};
        assertEquals(1, walkPigIntoPortal(true, travel, asked), "대조: 허용하면 한 번 넘어간다");
        assertEquals(1, asked[0]);
    }

    private static DimensionTestLevel frame(boolean allow, int[] asked) {
        var level = new DimensionTestLevel(NetherPortalBlock.OVERWORLD);
        level.events = new GameEvents() {
            @Override public boolean portalCreate(String dimension, java.util.List<PortalBlock> blocks, int reason, Object entity) {
                asked[0] += blocks.size();
                assertEquals(PORTAL_FIRE, reason);
                return allow;
            }
        };
        int obsidian = B.defaultState("minecraft:obsidian");
        for (int x = 0; x <= 3; x++) { level.setBlock(new Pos(x, -61, 0), obsidian, 18); level.setBlock(new Pos(x, -57, 0), obsidian, 18); }
        for (int y = -60; y <= -58; y++) { level.setBlock(new Pos(0, y, 0), obsidian, 18); level.setBlock(new Pos(3, y, 0), obsidian, 18); }
        return level;
    }

    @Test
    void portalCreateCancelLeavesTheFrameEmpty() {
        int[] asked = {0};
        var level = frame(false, asked);
        var shape = PortalShape.findEmpty(level, new Pos(1, -60, 0), Dir.AXIS_X);
        assertNotNull(shape, "2×3 틀");
        shape.createPortalBlocks();
        assertEquals(6, asked[0], "틀 안 6칸이 이벤트에 실린다");
        for (int x = 1; x <= 2; x++) for (int y = -60; y <= -58; y++)
            assertTrue(B.isAir(level.getBlockState(new Pos(x, y, 0))), "취소했으면 안은 공기 " + x + "," + y);
    }

    @Test
    void portalCreateAllowedFillsTheFrame() {
        int[] asked = {0};
        var level = frame(true, asked);
        PortalShape.findEmpty(level, new Pos(1, -60, 0), Dir.AXIS_X).createPortalBlocks();
        for (int x = 1; x <= 2; x++) for (int y = -60; y <= -58; y++)
            assertTrue(B.is(level.getBlockState(new Pos(x, y, 0)), "minecraft:nether_portal"), "대조: 허용하면 채워진다 " + x + "," + y);
    }

    /** 엔드 발판(END_PLATFORM): 엔티티가 있으면 이벤트가 오고(원인·엔티티·바뀔 칸), 취소하면 만들지 않는다. 엔티티가 없으면(월드 생성 쪽) 이벤트가 없다. */
    @Test
    void endPlatformEventCarriesEntityAndCancelBuildsNothing() {
        var seen = new java.util.ArrayList<GameEvents.PortalBlock>();
        int[] reason = {-1};
        Object[] who = {null};
        boolean[] allow = {false};
        var level = new DimensionTestLevel(NetherPortalBlock.OVERWORLD);
        level.events = new GameEvents() {
            @Override public boolean portalCreate(String dimension, java.util.List<PortalBlock> blocks, int r, Object entity) {
                seen.addAll(blocks);
                reason[0] = r;
                who[0] = entity;
                return allow[0];
            }
        };
        var center = new Pos(0, -60, 0);
        var traveler = new Object();
        org.domi.furnace.server.world.gen.feature.EndPlatformFeature.createEndPlatform(level, center, true, traveler);
        assertEquals(GameEvents.PORTAL_END_PLATFORM, reason[0]);
        assertSame(traveler, who[0]);
        assertEquals(25, seen.size(), "공기였던 5×5 발판 아래층만 바뀐다(위 3층은 이미 공기)");
        assertFalse(B.is(level.getBlockState(new Pos(1, -61, 1)), "minecraft:obsidian"), "취소하면 발판이 없다");
        seen.clear();
        allow[0] = true;
        org.domi.furnace.server.world.gen.feature.EndPlatformFeature.createEndPlatform(level, center, true, traveler);
        assertTrue(B.is(level.getBlockState(new Pos(2, -61, -2)), "minecraft:obsidian"), "허용하면 발판이 생긴다");
        // 엔티티 없음 = 월드 생성 쪽 호출: 이벤트 없이 만든다
        seen.clear();
        reason[0] = -1;
        org.domi.furnace.server.world.gen.feature.EndPlatformFeature.createEndPlatform(level, new Pos(10, -60, 10), true, null);
        assertEquals(-1, reason[0]);
        assertTrue(B.is(level.getBlockState(new Pos(10, -61, 10)), "minecraft:obsidian"));
    }

    /** 네더 도착 지옥문 생성(NETHER_PAIR): 틀·문이 모두 이벤트에 실리고(문은 축이 정해진 값), 취소하면 아무것도 만들지 않고 null 이다. */
    @Test
    void netherPairEventListsEverythingAndCancelBuildsNothing() {
        var seen = new java.util.ArrayList<GameEvents.PortalBlock>();
        int[] reason = {-1};
        boolean[] allow = {false};
        var level = new DimensionTestLevel(NetherPortalBlock.OVERWORLD);
        level.events = new GameEvents() {
            @Override public boolean portalCreate(String dimension, java.util.List<PortalBlock> blocks, int r, Object entity) {
                seen.addAll(blocks);
                reason[0] = r;
                return allow[0];
            }
        };
        var at = new Pos(0, -60, 0);
        assertNull(org.domi.furnace.server.block.types.PortalForcer.createPortal(level, at, Dir.AXIS_X, null), "취소하면 만들지 못한다");
        assertEquals(GameEvents.PORTAL_NETHER_PAIR, reason[0]);
        long portals = seen.stream().filter(b -> B.is(b.state(), "minecraft:nether_portal")).count();
        assertEquals(6, portals, "문 2×3");
        assertTrue(seen.stream().anyMatch(b -> B.is(b.state(), "minecraft:obsidian")), "틀도 실린다");
        for (var b : seen) assertFalse(B.is(level.getBlockState(b.pos()), "minecraft:nether_portal"), "취소하면 문이 없다");
        seen.clear();
        allow[0] = true;
        var rect = org.domi.furnace.server.block.types.PortalForcer.createPortal(level, at, Dir.AXIS_X, null);
        assertNotNull(rect);
        assertEquals(6, seen.stream().filter(b -> B.is(b.state(), "minecraft:nether_portal")).count());
    }
}
