// S→C player_rotation: 시선만 바꾼다(yaw, pitch 와 축마다 상대인지 — /rotate 가 플레이어에게 보낸다).
package org.domi.furnace.server.net.protocol.play;

import io.netty.buffer.ByteBuf;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.PacketIds;

@VanillaPort("net.minecraft.network.protocol.game.ClientboundPlayerRotationPacket")
public record PlayerRotation(float yRot, boolean relativeY, float xRot, boolean relativeX) implements Packet {

    public static final int ID = PacketIds.PLAY_CLIENTBOUND_PLAYER_ROTATION;

    @Override
    public int id() {
        return ID;
    }

    @Override
    public void write(ByteBuf buf) {
        buf.writeFloat(yRot);
        buf.writeBoolean(relativeY);
        buf.writeFloat(xRot);
        buf.writeBoolean(relativeX);
    }
}
