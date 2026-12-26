// S→C 점수: 주인, 방식(0 바꿈·1 지움), 목표 이름(없으면 "" — 지울 때 그 주인의 모든 점수), 바꿈이면 VarInt 점수.
package org.domi.furnace.server.net.protocol.play;

import io.netty.buffer.ByteBuf;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.PacketIds;

@VanillaPort("net.minecraft.network.protocol.game.ClientboundSetScorePacket")
public record SetScore(String owner, int method, String objectiveName, int score) implements Packet {

    public static final int ID = PacketIds.PLAY_CLIENTBOUND_SET_SCORE;
    public static final int METHOD_CHANGE = 0, METHOD_REMOVE = 1;

    public static SetScore change(String owner, String objectiveName, int score) { return new SetScore(owner, METHOD_CHANGE, objectiveName, score); }

    /** @param objectiveName 지울 목표(null 이면 그 주인의 모든 점수) */
    public static SetScore remove(String owner, String objectiveName) { return new SetScore(owner, METHOD_REMOVE, objectiveName, 0); }

    @Override
    public int id() { return ID; }

    @Override
    public void write(ByteBuf buf) {
        Types.writeString(buf, owner);
        Types.writeVarInt(buf, method);
        Types.writeString(buf, objectiveName == null ? "" : objectiveName);
        if (method != METHOD_REMOVE) Types.writeVarInt(buf, score);
    }
}
