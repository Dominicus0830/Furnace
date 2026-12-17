// NBT 조회 응답(관리자 F3+I 등). tag 가 비면 대상이 없다.
package org.domi.furnace.api.packet.clientbound;

import java.util.Objects;
import java.util.Optional;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundTagQueryPacket(int transactionId, Optional<NbtCompound> tag) implements ClientboundPacket, FieldBacked {

    public ClientboundTagQueryPacket { Objects.requireNonNull(tag, "tag"); }

    @Override
    public PacketType<ClientboundTagQueryPacket> type() { return PacketTypes.Clientbound.TAG_QUERY; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("transaction_id", transactionId).with("tag", tag); }

    public static ClientboundTagQueryPacket of(PacketStruct f) { return new ClientboundTagQueryPacket((Integer) f.get("transaction_id"), ((Optional<?>) f.get("tag")).map(o -> (NbtCompound) o)); }
}
