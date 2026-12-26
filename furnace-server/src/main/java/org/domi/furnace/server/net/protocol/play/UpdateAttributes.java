// 속성 갱신(clientbound update_attributes ): 엔티티, [속성 이름, 기본값, [수정자 UUID, 양, 연산]...]...
package org.domi.furnace.server.net.protocol.play;

import io.netty.buffer.ByteBuf;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.attribute.AttributeInstance;
import org.domi.furnace.server.attribute.AttributeModifier;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.PacketIds;

@VanillaPort("net.minecraft.network.protocol.game.ClientboundUpdateAttributesPacket")
public record UpdateAttributes(int entityId, List<AttributeInstance> attributes) implements Packet {

    public static final int ID = PacketIds.PLAY_CLIENTBOUND_UPDATE_ATTRIBUTES;

    /** 보낼 때까지 값이 바뀌지 않도록 속성(기본값·수정자)을 복사한 패킷 — 소유 스레드가 만들고 다른 스레드(netty)가 쓴다. */
    public static UpdateAttributes snapshot(int entityId, List<AttributeInstance> src) {
        List<AttributeInstance> copy = new java.util.ArrayList<>(src.size());
        for (AttributeInstance i : src) {
            AttributeInstance c = new AttributeInstance(i.attribute(), () -> {});
            c.setBaseValue(i.baseValue());
            for (AttributeModifier m : i.modifiers().values()) c.addOrReplaceModifier(m);
            copy.add(c);
        }
        return new UpdateAttributes(entityId, copy);
    }

    /** 수정자 UUID. 서버 쪽 id 가 아직 글자라 UUID 글자는 그대로, 아니면 이름에서 만든 UUID(같은 이름이면 늘 같다)를 쓴다. */
    public static UUID modifierUuid(AttributeModifier m) {
        try {
            return UUID.fromString(m.id());
        } catch (IllegalArgumentException e) {
            return UUID.nameUUIDFromBytes(m.id().getBytes(StandardCharsets.UTF_8));
        }
    }

    @Override public int id() { return ID; }

    @Override
    public void write(ByteBuf buf) {
        Types.writeVarInt(buf, entityId);
        Types.writeVarInt(buf, attributes.size());
        for (AttributeInstance i : attributes) {
            Types.writeString(buf, i.attribute().name());
            buf.writeDouble(i.baseValue());
            Types.writeVarInt(buf, i.modifiers().size());
            for (AttributeModifier m : i.modifiers().values()) {
                Types.writeUuid(buf, modifierUuid(m));
                buf.writeDouble(m.amount());
                buf.writeByte(m.operation());
            }
        }
    }
}
