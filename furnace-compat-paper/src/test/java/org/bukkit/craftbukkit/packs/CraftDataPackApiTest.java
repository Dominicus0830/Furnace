package org.bukkit.craftbukkit.packs;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Set;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.EntityType;
import org.bukkit.packs.DataPack;
import org.domi.furnace.api.datapack.DataPacks;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;

/** Server#getDataPackManager — Paper CraftDataPack·CraftDataPackManager 규칙. */
@SuppressWarnings("removal")
class CraftDataPackApiTest {

    @Test
    void packFollowsPaper() {
        var raw = new DataPacks.Pack("file/x.zip", Text.text("제목"), Text.text("설명"), false, DataPacks.Compatibility.TOO_OLD,
                Set.of("minecraft:bundle", "minecraft:trade_rebalance"), DataPacks.Source.PLUGIN, false, Text.text("x"), 48, 41, 48);
        DataPack p = new CraftDataPack(raw);
        assertEquals("제목", p.getTitle());
        assertEquals("설명", p.getDescription());
        assertEquals(48, p.getPackFormat());
        assertEquals(41, p.getMinSupportedPackFormat());
        assertEquals(48, p.getMaxSupportedPackFormat());
        assertEquals(DataPack.Compatibility.OLD, p.getCompatibility());
        assertEquals(DataPack.Source.DEFAULT, p.getSource(), "Paper: 플러그인 같은 모르는 출처는 DEFAULT");
        assertEquals(new NamespacedKey("minecraft", "file/x.zip"), p.getKey());
        assertEquals(2, p.getRequestedFeatures().size());
        assertEquals(DataPack.Compatibility.NEW, new CraftDataPack(new DataPacks.Pack("v", Text.text("v"), Text.text("d"), true,
                DataPacks.Compatibility.TOO_NEW, Set.of(), DataPacks.Source.BUILT_IN, true, Text.text("v"))).getCompatibility());
    }

    @Test
    void managerOnServerWithoutPacks() {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
            var m = Bukkit.getDataPackManager();
            assertSame(m, Bukkit.getServer().getDataPackManager());
            assertTrue(m.getDataPacks().isEmpty());
            assertNull(m.getDataPack(NamespacedKey.minecraft("vanilla")));
            assertThrows(IllegalArgumentException.class, () -> m.getDataPack(null));
            var world = Bukkit.getWorlds().get(0);
            assertTrue(m.getEnabledDataPacks(world).isEmpty());
            assertThrows(IllegalArgumentException.class, () -> m.getEnabledDataPacks(null));
            assertTrue(m.isEnabledByFeature(Material.STONE, world));
            assertTrue(m.isEnabledByFeature(EntityType.ZOMBIE, world));
            assertTrue(m.isEnabledByFeature(Material.BUNDLE, world), "1.21.2 부터 꾸러미는 늘 켜져 있다");
            assertTrue(m.isEnabledByFeature(Material.PALE_OAK_LOG, world), "1.21.4 부터 창백한 참나무는 늘 켜져 있다");
        }
    }
}
