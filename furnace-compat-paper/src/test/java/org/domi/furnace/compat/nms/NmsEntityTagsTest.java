package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.entity.Pig;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;

/** {@code Entity.tags} 리다이렉트: 스코어보드 태그를 더하고 빼면 NMS 집합이 따라가고, 집합에 넣으면 엔티티에 쓴다. */
class NmsEntityTagsTest {

    @Test
    void tagsFollowTheEntity() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().start()) {
            Bukkit.setServer(CraftServer.INSTANCE);
            var w = Bukkit.getWorlds().get(0);
            var at = new org.domi.furnace.api.world.BlockPos(0, 100, 0);
            Pig z = server.onRegion(at, () -> w.spawn(new Location(w, 0.5, 100, 0.5), Pig.class));
            var handle = ((CraftEntity) z).getHandle();
            server.onRegion(at, () -> {
            var tags = NmsEntityTags.tags(handle);
            assertFalse(tags.contains("a"));
            z.addScoreboardTag("a");
            assertTrue(NmsEntityTags.tags(handle).contains("a"));
            tags.add("b");
            assertTrue(z.getScoreboardTags().contains("b"));
            tags.remove("a");
            assertFalse(z.getScoreboardTags().contains("a"));
                return null;
            });
        }
    }
}
