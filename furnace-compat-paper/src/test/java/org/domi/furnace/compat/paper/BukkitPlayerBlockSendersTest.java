package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import org.bukkit.DyeColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.BlockState;
import org.bukkit.entity.Player;
import org.domi.furnace.api.packet.PacketTypes.Clientbound;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.Test;

/** Paper Player 의 블록·표지판·서버 링크 연출(구역 패킷·블록 엔티티 데이터·표지판 글·링크 목록). */
class BukkitPlayerBlockSendersTest {

    @Test
    void blockChangesGoOutPerSection() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            TestPlayer tp = server.join("Rhea");
            server.tick(2);
            Player p = Compat.player(tp.player());
            var world = p.getWorld();

            var posA = new org.domi.furnace.api.world.BlockPos(1, -60, 2);
            var posB = new org.domi.furnace.api.world.BlockPos(17, -60, 2);
            BlockState a = server.onRegion(posA, () -> {
                BlockState st = new Location(world, 1, -60, 2).getBlock().getState();
                st.setType(Material.STONE);
                return st;
            });
            BlockState b = server.onRegion(posB, () -> {
                BlockState st = new Location(world, 17, -60, 2).getBlock().getState();
                st.setType(Material.DIRT);
                return st;
            });
            p.sendBlockChanges(List.of(a, b));
            server.tick(1);
            var first = tp.awaitPacket(Clientbound.SECTION_BLOCKS_UPDATE, x -> x.get("section_pos").equals(sectionKey(0, -4, 0)));
            assertEquals(List.of((short) (1 << 8 | 2 << 4 | 4)), first.get("positions"));
            tp.awaitPacket(Clientbound.SECTION_BLOCKS_UPDATE, x -> x.get("section_pos").equals(sectionKey(1, -4, 0)));

            p.sendMultiBlockChange(Map.of(io.papermc.paper.math.Position.block(3, -60, 3), Material.GLASS.createBlockData()));
            server.tick(1);
            tp.awaitPacket(Clientbound.SECTION_BLOCKS_UPDATE, x -> x.get("section_pos").equals(sectionKey(0, -4, 0))
                    && ((List<?>) x.get("positions")).equals(List.of((short) (3 << 8 | 3 << 4 | 4))));
        }
    }

    @Test
    void signChangeAndTileUpdateSendBlockEntityData() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            TestPlayer tp = server.join("Rhea");
            server.tick(2);
            Player p = Compat.player(tp.player());
            Location at = new Location(p.getWorld(), 3, -60, 4);

            p.sendSignChange(at, new String[] {"a", null, "c", "d"}, DyeColor.RED, true);
            server.tick(1);
            var packet = tp.awaitPacket(Clientbound.BLOCK_ENTITY_DATA, x -> true);
            assertEquals("minecraft:sign", packet.get("type"));
            var tag = (org.domi.furnace.api.nbt.NbtCompound) packet.get("tag");
            var front = tag.getCompound("front_text");
            assertEquals("red", front.getString("color"));
            assertTrue(front.getBoolean("has_glowing_text"));
            assertEquals(4, front.getList("messages").size());
            assertThrows(IllegalArgumentException.class, () -> p.sendSignChange(at, new String[] {"a"}));
            assertThrows(IllegalArgumentException.class, () -> p.sendSignChange(at, new String[4], null));

            var sign = (org.bukkit.block.Sign) Material.OAK_SIGN.createBlockData().createBlockState();
            sign.setLine(0, "hello");
            p.sendBlockUpdate(at, sign);
            server.tick(1);
            var update = tp.awaitPacket(Clientbound.BLOCK_ENTITY_DATA, x -> x.get("tag").toString().contains("hello"));
            assertEquals("minecraft:sign", update.get("type"));
        }
    }

    @Test
    void openSignOpensTheEditorForThatSide() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            TestPlayer tp = server.join("Rhea");
            server.tick(2);
            Player p = Compat.player(tp.player());
            var pos = new org.domi.furnace.api.world.BlockPos(3, -60, 4);
            server.onRegion(pos, () -> {
                new Location(p.getWorld(), 3, -60, 4).getBlock().setType(Material.OAK_SIGN);
                return null;
            });
            var sign = (org.bukkit.block.Sign) server.onRegion(pos, () -> new Location(p.getWorld(), 3, -60, 4).getBlock().getState());
            p.openSign(sign, org.bukkit.block.sign.Side.BACK);
            server.tick(2);
            var packet = tp.awaitPacket(Clientbound.OPEN_SIGN_EDITOR, x -> true);
            assertEquals(false, packet.get("is_front_text"));
        }
    }

    @Test
    void sendLinksWritesTheKnownAndCustomEntries() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            TestPlayer tp = server.join("Rhea");
            server.tick(2);
            Player p = Compat.player(tp.player());
            var links = org.bukkit.craftbukkit.CraftServer.INSTANCE.getServerLinks().copy();
            links.setLink(org.bukkit.ServerLinks.Type.WEBSITE, java.net.URI.create("https://example.com/"));
            p.sendLinks(links);
            server.tick(1);
            var packet = tp.awaitPacket(Clientbound.SERVER_LINKS, x -> true);
            assertFalse(((List<?>) packet.get("links")).isEmpty());
        }
    }

    private static long sectionKey(int x, int y, int z) {
        return ((long) (x & 0x3FFFFF) << 42) | ((long) (z & 0x3FFFFF) << 20) | (y & 0xFFFFFL);
    }
}
