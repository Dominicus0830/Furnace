package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.net.URI;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.ServerLinks;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;

/** Paper ServerLinks: 서버 목록을 읽고 쓰며 setLink 는 같은 종류를 바꾸고 copy 는 서버에 닿지 않는다. */
class BukkitServerLinksTest {

    @Test
    void addSetRemoveAndCopy() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
            ServerLinks links = Bukkit.getServerLinks();
            assertTrue(links.getLinks().isEmpty());
            assertNull(links.getLink(ServerLinks.Type.SUPPORT));

            ServerLinks.ServerLink a = links.addLink(ServerLinks.Type.SUPPORT, URI.create("https://a.example/"));
            assertEquals(ServerLinks.Type.SUPPORT, a.getType());
            links.setLink(ServerLinks.Type.SUPPORT, URI.create("https://b.example/"));
            assertEquals(1, links.getLinks().size());
            assertEquals(URI.create("https://b.example/"), links.getLink(ServerLinks.Type.SUPPORT).getUrl());

            ServerLinks.ServerLink c = links.addLink(Component.text("Wiki"), URI.create("https://wiki.example/"));
            assertNull(c.getType());
            assertEquals(Component.text("Wiki"), c.displayName());
            assertEquals("Wiki", c.getDisplayName());
            assertEquals(2, links.getLinks().size());
            // 서버 쪽 목록과 같다(접속 때 보내는 것)
            assertEquals(2, org.domi.furnace.compat.paper.Compat.furnace().serverLinks().links().size());

            ServerLinks copy = links.copy();
            copy.addLink(ServerLinks.Type.NEWS, URI.create("https://n.example/"));
            assertEquals(3, copy.getLinks().size());
            assertEquals(2, links.getLinks().size());

            assertTrue(links.removeLink(c));
            assertFalse(links.removeLink(c));
            assertEquals(1, links.getLinks().size());
            assertThrows(IllegalArgumentException.class, () -> links.addLink(Component.text("x"), null));
        }
    }
}
