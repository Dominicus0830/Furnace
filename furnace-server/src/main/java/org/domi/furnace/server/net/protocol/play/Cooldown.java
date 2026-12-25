// S→C 아이템 재사용 대기(ClientboundCooldownPacket): 대기 묶음(use_cooldown 의 cooldown_group, 없으면 아이템 이름) + 틱 수(0 이면 끝남).
package org.domi.furnace.server.net.protocol.play;

import io.netty.buffer.ByteBuf;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.PacketIds;

@VanillaPort("net.minecraft.network.protocol.game.ClientboundCooldownPacket")
public record Cooldown(String cooldownGroup, int duration) implements Packet {

    public static final int ID = PacketIds.PLAY_CLIENTBOUND_COOLDOWN;

    @Override
    public int id() { return ID; }

    @Override
    public void write(ByteBuf buf) {
        Types.writeString(buf, cooldownGroup);
        Types.writeVarInt(buf, duration);
    }
}
