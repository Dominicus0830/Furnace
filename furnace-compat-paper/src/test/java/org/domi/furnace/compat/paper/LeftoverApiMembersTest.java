package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.io.StringReader;
import java.io.StringWriter;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.plugin.PluginAwareness;
import org.bukkit.plugin.PluginDescriptionFile;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;

/** Paper 1.20.1 공개 API 에서 빠져 있던 멤버들. */
class LeftoverApiMembersTest {

    @Test
    void descriptionKeepsAwarenessAndSaves() throws Exception {
        var d = new PluginDescriptionFile(new StringReader("name: A B\nversion: '1'\nmain: x.Y\nawareness: [UTF8]\n"));
        assertEquals("A B", d.getRawName());
        assertTrue(d.getAwareness().contains(PluginAwareness.Flags.UTF8));
        var out = new StringWriter();
        d.save(out);
        assertEquals("x.Y", new PluginDescriptionFile(new StringReader(out.toString())).getMain());
    }

    @Test
    void worldAndChunkDataMembers() {
        try (var server = FurnaceTestServer.builder().failFast(false).start()) {
            Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
            var w = Bukkit.getWorlds().get(0);
            assertNotNull(w.spigot());
            assertEquals(World.Environment.NETHER, World.Environment.getEnvironment(-1));
            assertNull(World.Environment.getEnvironment(7));
            assertTrue(Bukkit.getVersionMessage().contains(Bukkit.getBukkitVersion()));
            var data = Bukkit.createVanillaChunkData(w, 2, 2);
            assertEquals(Material.LEGACY_BEDROCK, data.getTypeAndData(1, data.getMinHeight(), 1).getItemType());
            data.setBlock(1, 0, 1, new org.bukkit.material.MaterialData(Material.LEGACY_STONE));
            assertEquals(Material.STONE, data.getType(1, 0, 1));
        }
    }
}
