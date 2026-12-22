package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.Axis;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Ageable;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Bisected;
import org.bukkit.block.data.Directional;
import org.bukkit.block.data.Levelled;
import org.bukkit.block.data.Lightable;
import org.bukkit.block.data.Orientable;
import org.bukkit.block.data.Powerable;
import org.bukkit.block.data.Rotatable;
import org.bukkit.block.data.Waterlogged;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.*;

/** BlockData 가 속성에 맞는 종류별 인터페이스(Ageable·Directional 등)가 되고 값이 읽고 써지는지 본다. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BlockDataSubtypesTest {

    FurnaceTestServer server;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void stairsAndSlab() {
        org.bukkit.block.data.type.Stairs st = assertInstanceOf(org.bukkit.block.data.type.Stairs.class, Material.OAK_STAIRS.createBlockData());
        assertEquals(org.bukkit.block.data.type.Stairs.Shape.STRAIGHT, st.getShape());
        st.setShape(org.bukkit.block.data.type.Stairs.Shape.INNER_LEFT);
        assertEquals("inner_left", st.getAsString().replaceAll(".*shape=([a-z_]+).*", "$1"));
        assertEquals(Bisected.Half.BOTTOM, st.getHalf());
        org.bukkit.block.data.type.Slab sl = assertInstanceOf(org.bukkit.block.data.type.Slab.class, Material.OAK_SLAB.createBlockData());
        assertEquals(org.bukkit.block.data.type.Slab.Type.BOTTOM, sl.getType());
        sl.setType(org.bukkit.block.data.type.Slab.Type.DOUBLE);
        assertEquals(org.bukkit.block.data.type.Slab.Type.DOUBLE, sl.getType());
        assertFalse(Material.CHEST.createBlockData() instanceof org.bukkit.block.data.type.Slab);
        assertFalse(Material.STONE.createBlockData() instanceof org.bukkit.block.data.type.Stairs);
    }

    @Test
    void ageable() {
        BlockData d = Material.WHEAT.createBlockData();
        Ageable a = assertInstanceOf(Ageable.class, d);
        assertEquals(0, a.getAge());
        assertEquals(7, a.getMaximumAge());
        a.setAge(7);
        assertEquals("minecraft:wheat[age=7]", d.getAsString());
        assertThrows(IllegalArgumentException.class, () -> a.setAge(8));
        assertFalse(Material.STONE.createBlockData() instanceof Ageable);
    }

    @Test
    void directionalLightablePowerableWaterlogged() {
        BlockData d = Material.FURNACE.createBlockData();
        Directional f = assertInstanceOf(Directional.class, d);
        f.setFacing(BlockFace.EAST);
        assertEquals(BlockFace.EAST, f.getFacing());
        assertEquals(java.util.Set.of(BlockFace.NORTH, BlockFace.SOUTH, BlockFace.WEST, BlockFace.EAST), f.getFaces());
        assertThrows(IllegalArgumentException.class, () -> f.setFacing(BlockFace.UP));
        Lightable l = assertInstanceOf(Lightable.class, d);
        l.setLit(true);
        assertTrue(l.isLit());
        assertTrue(Material.LEVER.createBlockData() instanceof Powerable);
        Waterlogged w = assertInstanceOf(Waterlogged.class, Material.OAK_STAIRS.createBlockData());
        w.setWaterlogged(true);
        assertTrue(w.isWaterlogged());
        BlockData c = d.clone();
        assertInstanceOf(Directional.class, c);
        assertEquals(d, c);
    }

    @Test
    void levelledBisectedOrientableRotatable() {
        Levelled lv = assertInstanceOf(Levelled.class, Material.WATER.createBlockData());
        lv.setLevel(3);
        assertEquals(3, lv.getLevel());
        assertEquals(15, lv.getMaximumLevel());
        Bisected b = assertInstanceOf(Bisected.class, Material.OAK_STAIRS.createBlockData());
        b.setHalf(Bisected.Half.TOP);
        assertEquals(Bisected.Half.TOP, b.getHalf());
        Bisected tall = assertInstanceOf(Bisected.class, Material.TALL_GRASS.createBlockData());
        tall.setHalf(Bisected.Half.TOP);
        assertEquals("minecraft:tall_grass[half=upper]", ((BlockData) tall).getAsString());
        Orientable o = assertInstanceOf(Orientable.class, Material.OAK_LOG.createBlockData());
        o.setAxis(Axis.X);
        assertEquals(Axis.X, o.getAxis());
        Rotatable r = assertInstanceOf(Rotatable.class, Material.OAK_SIGN.createBlockData());
        r.setRotation(BlockFace.WEST);
        assertEquals(BlockFace.WEST, r.getRotation());
        assertEquals("minecraft:oak_sign[rotation=4,waterlogged=false]", ((BlockData) r).getAsString());
    }

    @Test
    void multipleFacingNoteBlockTripwireAndFriends() {
        var mf = assertInstanceOf(org.bukkit.block.data.MultipleFacing.class, Material.OAK_FENCE.createBlockData());
        mf.setFace(BlockFace.NORTH, true);
        assertTrue(mf.hasFace(BlockFace.NORTH));
        assertEquals(java.util.Set.of(BlockFace.NORTH), mf.getFaces());
        assertEquals(java.util.Set.of(BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST), mf.getAllowedFaces());
        assertFalse(Material.COBBLESTONE_WALL.createBlockData() instanceof org.bukkit.block.data.MultipleFacing);
        assertInstanceOf(org.bukkit.block.data.MultipleFacing.class, Material.MUSHROOM_STEM.createBlockData());
        var nb = assertInstanceOf(org.bukkit.block.data.type.NoteBlock.class, Material.NOTE_BLOCK.createBlockData());
        nb.setInstrument(org.bukkit.Instrument.BASS_DRUM);
        nb.setNote(new org.bukkit.Note(7));
        assertEquals(org.bukkit.Instrument.BASS_DRUM, nb.getInstrument());
        assertEquals(7, nb.getNote().getId());
        assertEquals("minecraft:note_block[instrument=basedrum,note=7,powered=false]", ((BlockData) nb).getAsString());
        var tw = assertInstanceOf(org.bukkit.block.data.type.Tripwire.class, Material.TRIPWIRE.createBlockData());
        tw.setDisarmed(true);
        tw.setAttached(true);
        assertTrue(tw.isDisarmed() && tw.isAttached());
        assertInstanceOf(org.bukkit.block.data.type.Fire.class, Material.FIRE.createBlockData());
        assertInstanceOf(org.bukkit.block.data.type.Observer.class, Material.OBSERVER.createBlockData());
        var bed = assertInstanceOf(org.bukkit.block.data.type.Bed.class, Material.RED_BED.createBlockData());
        bed.setPart(org.bukkit.block.data.type.Bed.Part.HEAD);
        assertEquals(org.bukkit.block.data.type.Bed.Part.HEAD, bed.getPart());
        var fl = assertInstanceOf(org.bukkit.block.data.type.Farmland.class, Material.FARMLAND.createBlockData());
        assertEquals(7, fl.getMaximumMoisture());
    }
}
