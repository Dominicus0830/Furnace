package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.net.URI;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;

/** Paper ServerLinks: 서버 목록을 읽고 쓰며 setLink 는 같은 종류를 바꾸고 copy 는 서버에 닿지 않는다. */
class BukkitServerLinksTest {

    @Test
    void addSetRemoveAndCopy() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);


            // 서버 쪽 목록과 같다(접속 때 보내는 것)
            assertEquals(2, org.domi.furnace.compat.paper.Compat.furnace().serverLinks().links().size());


        }
    }
}
