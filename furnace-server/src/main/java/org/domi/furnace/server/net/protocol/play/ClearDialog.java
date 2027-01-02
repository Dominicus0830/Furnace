// S→C 열린 대화 창 닫기(내용 없음).
package org.domi.furnace.server.net.protocol.play;

import io.netty.buffer.ByteBuf;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.PacketIds;

@VanillaPort("net.minecraft.network.protocol.common.ClientboundClearDialogPacket")
public record ClearDialog() implements Packet {

    public static final int ID = PacketIds.PLAY_CLIENTBOUND_CLEAR_DIALOG;

    @Override
    public int id() { return ID; }

    @Override
    public void write(ByteBuf buf) { }
}
