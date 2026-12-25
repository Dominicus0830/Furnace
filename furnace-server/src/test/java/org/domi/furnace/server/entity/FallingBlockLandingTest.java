// 떨어지는 블록이 내려앉아 블록이 되는 순간: 바닐라 FallingBlockEntity.tick 처럼 보는 사람에게 block_update 를 바로 보낸다.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import java.util.UUID;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.play.BlockUpdate;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class FallingBlockLandingTest {

    @BeforeAll
    static void install() {
        org.domi.furnace.server.item.ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    /** 바닐라 FallingBlockEntity.getTypeName: "떨어지는 모래"처럼 블록 이름이 붙는다. */
    @Test
    void isNamedByItsBlock() {
        var level = new BlockPlacementTest.TestLevel();
        FallingBlockEntity sand = FallingBlockEntity.fall(level, new Pos(2, -56, 2), B.defaultState("minecraft:sand"));
        assertEquals(org.domi.furnace.api.text.Text.translatable("entity.minecraft.falling_block_type",
                org.domi.furnace.api.text.Text.translatable("block.minecraft.sand")), sand.getName());
    }

    @Test
    void landingSendsBlockUpdateToViewers() {
        var level = new BlockPlacementTest.TestLevel();
        int sandState = B.defaultState("minecraft:sand");
        Pos landing = new Pos(2, -60, 2);
        level.setBlock(landing.below(), B.defaultState("minecraft:stone"), 3);
        FallingBlockEntity sand = FallingBlockEntity.fall(level, new Pos(2, -56, 2), sandState);

        var ch = new ConcurrentEmbeddedChannel();
        Player viewer = new Player(900, UUID.randomUUID(), "viewer", ch);
        viewer.applyMove(0.5, -60, 5.5, 0, 0, true);
        sand.tracker = new EntityTracker(sand, 160);
        sand.tracker.updatePlayer(viewer, new EntityTracker.Viewers() {
            @Override public int viewDistance(Player p) { return 10; }
            @Override public boolean chunkTracked(Player p, int cx, int cz) { return true; }
        });
        ByteBuf expected = Unpooled.buffer();
        Types.writeVarInt(expected, BlockUpdate.ID);
        new BlockUpdate(landing.x(), landing.y(), landing.z(), sandState).write(expected);
        assertEquals(0, count(ch, expected), "떨어지는 동안은 없다");

        for (int i = 0; i < 100 && !sand.isRemoved(); i++) sand.tick();

        assertEquals(sandState, level.getBlockState(landing));
        assertEquals(1, count(ch, expected), "내려앉은 틱에 한 번");
    }

    /** 채널에 쌓인 패킷 가운데 expected 와 같은 것의 수(읽은 것은 비운다). */
    private static int count(ConcurrentEmbeddedChannel ch, ByteBuf expected) {
        ch.runPendingTasks();
        int n = 0;
        Object o;
        while ((o = ch.readOutbound()) != null) if (ByteBufUtil.equals((ByteBuf) o, expected)) n++;
        return n;
    }
}
