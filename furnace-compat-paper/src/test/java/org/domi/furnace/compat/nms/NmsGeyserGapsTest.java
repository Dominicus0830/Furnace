package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import io.netty.buffer.ByteBuf;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** Geyser 가 부르는 한 줄짜리 둘(ServerLevel.getPlayerByUUID·Block.getCloneItemStack). */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NmsGeyserGapsTest {

    FurnaceTestServer server;
    ServerLevel level;
    TestPlayer tp;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        tp = server.join("Geysery");
        server.tick(3);
        level = ((CraftWorld) Compat.player(tp.player()).getWorld()).getHandle();
    }

    @AfterAll
    void stop() { server.close(); }

    private static byte[] bytes(ByteBuf b) {
        byte[] out = new byte[b.readableBytes()];
        b.getBytes(b.readerIndex(), out);
        return out;
    }

    @Test
    void playerByUuidFindsOnlineOnes() {
        UUID id = Compat.player(tp.player()).getUniqueId();
        assertEquals(id, level.getPlayerByUUID(id).getUUID());
        assertNull(level.getPlayerByUUID(UUID.randomUUID()));
    }

    @Test
    void cloneItemStackIsOneOfTheBlockItem() {
        var stack = Blocks.STONE.getCloneItemStack(level, BlockPos.ZERO, Blocks.STONE.defaultBlockState());
        assertEquals(net.minecraft.world.item.Items.STONE, stack.getItem());
        assertEquals(1, stack.getCount());
    }
}
