// S→C game_test_highlight_pos — /test pos 가 본 칸: 절대 좌표와 시험 구조물 안 좌표.
package org.domi.furnace.server.net.protocol.play;

import io.netty.buffer.ByteBuf;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.PacketIds;

@VanillaPort("net.minecraft.network.protocol.game.ClientboundGameTestHighlightPosPacket")
public record GameTestHighlightPos(Pos absolute, Pos relative) implements Packet {

    public static final int ID = PacketIds.PLAY_CLIENTBOUND_GAME_TEST_HIGHLIGHT_POS;

    @Override
    public int id() {
        return ID;
    }

    @Override
    public void write(ByteBuf buf) {
        Types.writeBlockPos(buf, absolute.x(), absolute.y(), absolute.z());
        Types.writeBlockPos(buf, relative.x(), relative.y(), relative.z());
    }
}
