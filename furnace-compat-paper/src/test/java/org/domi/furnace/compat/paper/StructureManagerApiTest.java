package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.Random;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.structure.Mirror;
import org.bukkit.block.structure.StructureRotation;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.structure.Structure;
import org.bukkit.structure.StructureManager;
import org.bukkit.util.BlockVector;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** Paper Server#getStructureManager·Structure·Palette: 채우기·놓기·등록·스트림 저장/읽기·복사·영속 데이터. 기대값은 Paper 1.21.1 jar 의 CraftStructure* 몸통. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class StructureManagerApiTest {

    FurnaceTestServer server;
    TestPlayer tp;
    CraftWorld world;
    BlockPos at;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        tp = server.join("Struct");
        server.tick(3);
        var loc = tp.player().location();
        at = new BlockPos((int) Math.floor(loc.x()) + 2, (int) Math.floor(loc.y()) + 3, (int) Math.floor(loc.z()) + 2);
        world = (CraftWorld) Compat.player(tp.player()).getWorld();
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void fillPlaceRegisterAndStreams() throws Exception {
        StructureManager m = Bukkit.getStructureManager();
        assertSame(m, Bukkit.getServer().getStructureManager());
        server.onRegion(at, () -> {
            world.getBlockAt(at.x(), at.y(), at.z()).setType(Material.STONE);
            world.getBlockAt(at.x() + 1, at.y(), at.z()).setType(Material.GOLD_BLOCK);
            Structure s = m.createStructure();
            assertEquals(0, s.getPaletteCount());
            s.fill(new Location(world, at.x(), at.y(), at.z()), new BlockVector(2, 1, 1), false);
            assertEquals(new BlockVector(2, 1, 1), s.getSize());
            assertEquals(1, s.getPaletteCount());
            var blocks = s.getPalettes().get(0).getBlocks();
            assertEquals(2, s.getPalettes().get(0).getBlockCount());
            assertTrue(blocks.stream().anyMatch(b -> b.getType() == Material.GOLD_BLOCK && b.getX() == 1 && b.getY() == 0 && b.getZ() == 0), blocks.toString());

            // 등록한 것은 같은 템플릿 — 뒤의 fill 이 getStructure 로 본 것에도 보인다
            NamespacedKey key = new NamespacedKey("test", "api");
            assertNull(m.registerStructure(key, s));
            assertEquals(new BlockVector(2, 1, 1), m.getStructure(key).getSize());
            s.fill(new Location(world, at.x(), at.y(), at.z()), new Location(world, at.x() + 1, at.y() + 1, at.z() + 1), false);   // Paper: 크기 = 모서리 차(+1 없음)
            assertEquals(new BlockVector(1, 1, 1), m.getStructure(key).getSize());
            assertTrue(m.getStructures().containsKey(key));
            assertTrue(m.getStructureFile(key).getPath().replace('\\', '/').endsWith("generated/test/structures/api.nbt"));
            assertNotNull(m.unregisterStructure(key));
            assertNull(m.getStructure(key));
            var bad = assertThrows(IllegalArgumentException.class, () -> m.loadStructure(new NamespacedKey("test", "a//b")));
            assertEquals("Resource key for Structures can not contain \"//\"", bad.getMessage());

            // 영속 데이터는 저장·읽기·복사로 따라간다
            s.fill(new Location(world, at.x(), at.y(), at.z()), new BlockVector(2, 1, 1), false);
            NamespacedKey pk = new NamespacedKey("test", "owner");
            s.getPersistentDataContainer().set(pk, PersistentDataType.STRING, "me");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            Structure back;
            try {
                m.saveStructure(out, s);
                back = m.loadStructure(new ByteArrayInputStream(out.toByteArray()));
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
            assertEquals(new BlockVector(2, 1, 1), back.getSize());
            assertEquals("me", back.getPersistentDataContainer().get(pk, PersistentDataType.STRING));
            Structure copy = m.copy(s);
            assertEquals("me", copy.getPersistentDataContainer().get(pk, PersistentDataType.STRING));

            // 놓기: 시계 방향 90 도 → (1,0,0) 의 금이 (0,0,1) 로 간다
            int px = at.x(), py = at.y() + 2, pz = at.z();
            world.getBlockAt(px, py, pz + 1).setType(Material.DIRT);
            s.place(new Location(world, px, py, pz), false, StructureRotation.CLOCKWISE_90, Mirror.NONE, -1, 1.0F, new Random(7));
            assertEquals(Material.STONE, world.getBlockAt(px, py, pz).getType());
            assertEquals(Material.GOLD_BLOCK, world.getBlockAt(px, py, pz + 1).getType());
            var iae = assertThrows(IllegalArgumentException.class,
                    () -> s.place(new Location(world, px, py, pz), false, StructureRotation.NONE, Mirror.NONE, 0, 2.0F, new Random(7)));
            assertEquals("Integrity value (%S) must be between 0 and 1 inclusive [2.0]", iae.getMessage());
            var pal = assertThrows(IllegalArgumentException.class,
                    () -> s.place(new Location(world, px, py, pz), false, StructureRotation.NONE, Mirror.NONE, 4, 1.0F, new Random(7)));
            assertEquals("Palette index out of bounds. Got 4 where there are only 1 palettes available.", pal.getMessage());
            return null;
        });
    }

    @Test
    void transformersSeeEveryBlockAndEntity() {
        StructureManager m = Bukkit.getStructureManager();
        server.onRegion(at, () -> {
            int bx = at.x(), by = at.y() + 6, bz = at.z();
            world.getBlockAt(bx, by, bz).setType(Material.STONE);
            world.getBlockAt(bx + 1, by, bz).setType(Material.GOLD_BLOCK);
            var stand = world.spawnEntity(new Location(world, bx + 0.5, by + 1, bz + 0.5), org.bukkit.entity.EntityType.ARMOR_STAND);
            Structure s = m.createStructure();
            s.fill(new Location(world, bx, by, bz), new BlockVector(2, 2, 1), true);
            stand.remove();
            assertEquals(1, s.getEntityCount());
            assertEquals(org.bukkit.entity.EntityType.ARMOR_STAND, s.getEntities().get(0).getType());

            // 블록 변형기: 금 → 다이아몬드. 원래 상태는 놓으려던 것, 엔티티 변형기가 false 면 넣지 않는다
            java.util.List<Material> originals = new java.util.ArrayList<>();
            org.bukkit.util.BlockTransformer gold = (region, x, y, z, current, state) -> {
                originals.add(state.getOriginal().getType());
                return current.getType() == Material.GOLD_BLOCK ? Material.DIAMOND_BLOCK.createBlockData().createBlockState() : current;
            };
            java.util.List<org.bukkit.entity.EntityType> seen = new java.util.ArrayList<>();
            org.bukkit.util.EntityTransformer deny = (region, x, y, z, entity, allowed) -> {
                seen.add(entity.getType());
                return false;
            };
            int px = bx, py = by + 3, pz = bz;
            s.place(new Location(world, px, py, pz), true, StructureRotation.NONE, Mirror.NONE, 0, 1.0F, new Random(3),
                    java.util.List.of(gold), java.util.List.of(deny));
            assertEquals(Material.STONE, world.getBlockAt(px, py, pz).getType());
            assertEquals(Material.DIAMOND_BLOCK, world.getBlockAt(px + 1, py, pz).getType());
            assertTrue(originals.contains(Material.GOLD_BLOCK), originals.toString());
            assertEquals(java.util.List.of(org.bukkit.entity.EntityType.ARMOR_STAND), seen);
            assertTrue(world.getNearbyEntities(new Location(world, px + 0.5, py + 1, pz + 0.5), 1.5, 1.5, 1.5).stream()
                    .noneMatch(e -> e.getType() == org.bukkit.entity.EntityType.ARMOR_STAND));
            // 엔티티 변형기가 허락하면 넣는다
            s.place(new Location(world, px, py, pz), true, StructureRotation.NONE, Mirror.NONE, 0, 1.0F, new Random(3),
                    java.util.List.of(), java.util.List.of((region, x, y, z, entity, allowed) -> allowed));
            return null;
        });
        server.tick(1);
        server.onRegion(at, () -> {
            int px = at.x(), py = at.y() + 9, pz = at.z();
            assertTrue(world.getNearbyEntities(new Location(world, px + 0.5, py + 1, pz + 0.5), 1.5, 1.5, 1.5).stream()
                    .anyMatch(e -> e.getType() == org.bukkit.entity.EntityType.ARMOR_STAND));
            return null;
        });
    }
}
