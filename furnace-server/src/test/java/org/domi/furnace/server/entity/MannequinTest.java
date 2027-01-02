// 마네킹(바닐라 Avatar·Mannequin, 1.21.9): 기본값, 저장·되읽기, 자세별 몸 크기, 메타데이터 직렬화.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;
import org.domi.furnace.server.net.protocol.play.SetEntityData;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class MannequinTest {

    @BeforeAll
    static void install() {
        org.domi.furnace.server.item.ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    private static Mannequin load(NbtCompound in) {
        in.putString("id", "minecraft:mannequin");
        Mannequin m = (Mannequin) Entities.load(new BlockPlacementTest.TestLevel(), in);
        assertNotNull(m);
        return m;
    }

    private static NbtList strings(String... v) {
        NbtList l = new NbtList(NbtIo.TAG_STRING);
        for (String s : v) l.add(s);
        return l;
    }

    @Test
    void defaults() {
        Mannequin m = load(new NbtCompound());
        assertEquals(127, m.layers());
        assertFalse(m.isImmovable());
        assertFalse(m.isLeftHanded());
        assertNotNull(m.description());
        NbtCompound out = m.save();
        assertEquals("standing", out.tags().get("pose"));
        assertFalse(out.tags().containsKey("description"));
        assertEquals(1.8F, m.bbHeight(), 1e-6);
    }

    @Test
    void savedFieldsComeBack() {
        NbtCompound in = new NbtCompound();
        in.putString("profile", "Steve");
        in.put("hidden_layers", strings("cape", "hat"));
        in.putString("main_hand", "left");
        in.putString("pose", "sleeping");
        in.putBoolean("immovable", true);
        in.putBoolean("hide_description", true);
        Mannequin m = load(in);
        assertEquals(127 & ~1 & ~64, m.layers());
        assertTrue(m.isLeftHanded() && m.isImmovable());
        assertNull(m.description());
        assertEquals("Steve", m.profile().get("name"));
        assertEquals(0.2F, m.bbHeight(), 1e-6);
        NbtCompound out = m.save();
        assertEquals("sleeping", out.tags().get("pose"));
        assertEquals("left", out.tags().get("main_hand"));
        assertEquals(load(out).profile(), m.profile());
        new SetEntityData(m.id(), m.entityData.nonDefaultValues()).write(io.netty.buffer.Unpooled.buffer());
    }

    @Test
    void unknownLayerShowsEverything() {
        NbtCompound in = new NbtCompound();
        in.put("hidden_layers", strings("cape", "nose"));
        assertEquals(127, load(in).layers());
    }

    @Test
    void profileComponentOfSpawningItemIsApplied() {
        Mannequin m = load(new NbtCompound());
        ItemStack egg = org.domi.furnace.server.item.ItemTools.with(
                new ItemStack(org.domi.furnace.server.item.ItemContext.id("minecraft:item", "minecraft:pig_spawn_egg"), 1), "minecraft:profile", "Steve");
        EntityStackConfig.apply(new BlockPlacementTest.TestLevel(), egg, null, m);
        assertEquals("Steve", m.profile().get("name"));
    }
}
