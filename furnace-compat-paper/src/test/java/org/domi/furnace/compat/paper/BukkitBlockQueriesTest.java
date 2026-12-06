package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.PistonMoveReaction;
import org.bukkit.util.BoundingBox;
import org.domi.furnace.api.concurrent.ThreadOwnershipException;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.*;

/** Paper 1.21.1 CraftBlock 의 상태 속성·모양·레드스톤·바이옴 기후·틱 멤버. 기대값은 바닐라 상태 값과 Paper CraftBlock 몸통에서. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitBlockQueriesTest {

    FurnaceTestServer server;
    TestPlayer tp;
    World world;
    BlockPos origin;
    int next;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        tp = server.join("Quill");
        server.tick(3);
        var loc = tp.player().location();
        origin = new BlockPos(((int) Math.floor(loc.x()) & ~15) + 32, -20, (int) Math.floor(loc.z()) & ~15);
        server.loadChunk(origin.chunkX(), origin.chunkZ());
        world = Compat.world(server.overworld());
    }

    @AfterAll
    void stop() { server.close(); }

    <T> T owner(Supplier<T> task) { return server.onRegion(origin, task); }

    /** 같은 청크 안에서 시험마다 다른 칸(둘레가 공기). */
    Block fresh() {
        int i = next++;
        return world.getBlockAt(origin.x() + (i % 4) * 4, origin.y(), origin.z() + (i / 4) * 4);
    }

    void set(Block b, String data) { owner(() -> { b.setBlockData(Bukkit.createBlockData(data)); return null; }); }

    @Test
    void stateFlagsFollowVanillaStates() {
        Block b = fresh();
        set(b, "minecraft:stone");
        assertTrue(owner(b::isSolid));
        assertTrue(owner(b::isBuildable));
        assertFalse(owner(b::isReplaceable));
        assertTrue(owner(b::isCollidable));
        assertFalse(owner(b::isPassable));
        assertFalse(owner(b::isBurnable));
        assertEquals(PistonMoveReaction.MOVE, owner(b::getPistonMoveReaction));
        assertEquals("block.minecraft.stone", owner(b::getTranslationKey));

        set(b, "minecraft:short_grass");
        assertFalse(owner(b::isSolid));
        assertTrue(owner(b::isReplaceable));
        assertTrue(owner(b::isPassable));
        assertFalse(owner(b::isCollidable));
        assertTrue(owner(b::isBurnable));
        assertEquals(PistonMoveReaction.BREAK, owner(b::getPistonMoveReaction));

        set(b, "minecraft:bedrock");   // Paper: 부술 수 없는 블록은 BLOCK
        assertEquals(PistonMoveReaction.BLOCK, owner(b::getPistonMoveReaction));
        set(b, "minecraft:obsidian");   // 바닐라 흑요석은 속성으로는 밀린다(피스톤이 따로 막는다)
        assertEquals(PistonMoveReaction.MOVE, owner(b::getPistonMoveReaction));
        set(b, "minecraft:air");
    }

    @Test
    @SuppressWarnings("deprecation")
    void soundGroupsComeFromTheBlockSoundTable() {
        Block b = fresh();
        set(b, "minecraft:oak_planks");
        var g = owner(b::getBlockSoundGroup);
        assertEquals(1.0F, g.getVolume());
        assertEquals(1.0F, g.getPitch());
        assertEquals(org.bukkit.Sound.BLOCK_WOOD_BREAK, g.getBreakSound());
        assertEquals(org.bukkit.Sound.BLOCK_WOOD_STEP, g.getStepSound());
        assertSame(g, owner(b::getBlockSoundGroup));   // Paper 처럼 같은 소리 종류는 같은 객체
        assertEquals(org.bukkit.Sound.BLOCK_WOOD_PLACE, owner(b::getSoundGroup).getPlaceSound());
        set(b, "minecraft:air");
    }

    @Test
    void shapesAreInWorldCoordinates() {
        Block b = fresh();
        set(b, "minecraft:oak_slab[type=bottom]");
        BoundingBox box = owner(b::getBoundingBox);
        assertEquals(new BoundingBox(b.getX(), b.getY(), b.getZ(), b.getX() + 1, b.getY() + 0.5, b.getZ() + 1), box);
        var shape = owner(b::getCollisionShape);
        assertEquals(1, shape.getBoundingBoxes().size());
        assertTrue(shape.overlaps(new BoundingBox(0.2, 0.2, 0.2, 0.3, 0.3, 0.3)));
        assertFalse(shape.overlaps(new BoundingBox(0.2, 0.7, 0.2, 0.3, 0.8, 0.3)));

        set(b, "minecraft:air");
        assertEquals(new BoundingBox(), owner(b::getBoundingBox));
        assertTrue(owner(b::getCollisionShape).getBoundingBoxes().isEmpty());
    }

    @Test
    void rayTraceHitsOnlyThisBlock() {
        Block b = fresh();
        set(b, "minecraft:oak_slab[type=bottom]");
        var start = new org.bukkit.Location(world, b.getX() + 0.5, b.getY() + 2, b.getZ() + 0.5);
        var down = new org.bukkit.util.Vector(0, -1, 0);
        var r = owner(() -> b.rayTrace(start, down, 5, org.bukkit.FluidCollisionMode.NEVER));
        assertNotNull(r);
        assertEquals(BlockFace.UP, r.getHitBlockFace());
        assertEquals(b, r.getHitBlock());
        assertEquals(b.getY() + 0.5, r.getHitPosition().getY(), 1e-9);
        assertNull(owner(() -> b.rayTrace(start, down, 1, org.bukkit.FluidCollisionMode.NEVER)));   // 모자라는 거리
        assertNull(owner(() -> b.rayTrace(start, down, -1, org.bukkit.FluidCollisionMode.NEVER)));
        assertNull(owner(() -> b.getRelative(BlockFace.UP).rayTrace(start, down, 5, org.bukkit.FluidCollisionMode.NEVER)));   // 공기
        assertThrows(IllegalArgumentException.class, () -> owner(() -> b.rayTrace(start, new org.bukkit.util.Vector(), 5, org.bukkit.FluidCollisionMode.NEVER)));
        set(b, "minecraft:air");
    }

    @Test
    void canPlaceAsksTheBlockBehaviour() {
        Block b = fresh();
        set(b, "minecraft:air");
        assertFalse(owner(() -> b.canPlace(Bukkit.createBlockData("minecraft:torch"))));   // 아래가 공기
        set(b.getRelative(BlockFace.DOWN), "minecraft:stone");
        assertTrue(owner(() -> b.canPlace(Bukkit.createBlockData("minecraft:torch"))));
        set(b.getRelative(BlockFace.DOWN), "minecraft:air");
        assertThrows(IllegalArgumentException.class, () -> owner(() -> b.canPlace(null)));
    }

    @Test
    void redstonePowerMatchesPaper() {
        Block b = fresh();
        set(b, "minecraft:stone");
        Block east = b.getRelative(BlockFace.EAST);
        assertFalse(owner(b::isBlockPowered));
        assertEquals(0, (int) owner(b::getBlockPower));

        set(east, "minecraft:redstone_block");   // 레드스톤 블록은 약한 신호만 — 직접 신호 0
        assertFalse(owner(b::isBlockPowered));
        assertTrue(owner(b::isBlockIndirectlyPowered));
        // Paper isBlockFacePowered(face) = 이 칸이 face 쪽으로 내는 신호(Level.hasSignal(이 칸, face)) — 돌은 직접 신호가 없어 0
        assertFalse(owner(() -> b.isBlockFacePowered(BlockFace.EAST)));
        assertTrue(owner(() -> east.isBlockFacePowered(BlockFace.EAST)));
        assertEquals(15, (int) owner(b::getBlockPower));   // SELF: 가루가 아니면 이웃 신호 있으니 15
        assertEquals(0, (int) owner(() -> b.getBlockPower(BlockFace.EAST)));   // 그 면만: 가루가 아니고 이 칸이 그 쪽으로 내는 신호도 없다
        assertEquals(0, (int) owner(() -> b.getBlockPower(BlockFace.WEST)));

        // 가루는 세기 그대로: 돌 ← 가루 ← 레드스톤 블록(가루 세기 15)
        Block east2 = east.getRelative(BlockFace.EAST);
        set(east2, "minecraft:redstone_block");
        set(east.getRelative(BlockFace.DOWN), "minecraft:stone");   // 가루가 버틸 바닥
        set(east, "minecraft:redstone_wire");
        server.tick(2);
        var types = Compat.furnace().blockTypes();
        int wire = owner(() -> Integer.parseInt(types.byStateId(types.stateId(((CompatBlockData) east.getBlockData()).furnace())).orElseThrow().properties().get("power")));
        assertEquals(15, wire);
        assertEquals(15, (int) owner(() -> b.getBlockPower(BlockFace.EAST)));
        assertTrue(owner(() -> b.isBlockFaceIndirectlyPowered(BlockFace.EAST)));
        set(east2, "minecraft:air");
        set(east, "minecraft:air");
        set(east.getRelative(BlockFace.DOWN), "minecraft:air");
        set(b, "minecraft:air");
    }

    @Test
    void climateAndOwnership() {
        Block b = fresh();
        double t = owner(b::getTemperature);
        double h = owner(b::getHumidity);
        // 슈퍼플랫 시험 월드의 평원(0.8, 강수량 0.4) — y=-20 은 높이 보정 밖
        assertEquals(0.8, t, 1e-6);
        assertEquals(0.4, h, 1e-6);
        assertEquals(owner(() -> world.getBiome(b.getX(), b.getY(), b.getZ())), owner(b::getComputedBiome));
        assertThrows(ThreadOwnershipException.class, b::isPassable);
        assertThrows(ThreadOwnershipException.class, b::isBlockPowered);
    }

    @Test
    void randomTickRunsTheBehaviour() {
        Block b = fresh();
        set(b.getRelative(BlockFace.DOWN), "minecraft:farmland[moisture=0]");
        set(b, "minecraft:wheat[age=7]");
        // 다 자란 밀의 무작위 틱은 아무것도 안 바꾼다(나이 최대) — 던지지 않고 돈다
        owner(() -> { b.randomTick(); b.tick(); b.fluidTick(); return null; });
        assertEquals(Material.WHEAT, owner(b::getType));
        set(b, "minecraft:air");
        set(b.getRelative(BlockFace.DOWN), "minecraft:air");
    }
}
