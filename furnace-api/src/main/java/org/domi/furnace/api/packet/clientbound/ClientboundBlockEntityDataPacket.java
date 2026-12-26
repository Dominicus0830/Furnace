// 블록 엔티티 데이터 보내기(표지판 글·상자 열림 등 클라이언트가 그릴 값). type 은 "minecraft:sign" 같은 블록 엔티티 종류.
package org.domi.furnace.api.packet.clientbound;

import java.util.Objects;
import java.util.Optional;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

/** @param tag 블록 엔티티 내용. 빈 묶음은 바닐라처럼 "내용 없음"으로 나간다. */
public record ClientboundBlockEntityDataPacket(BlockPos pos, String entityType, NbtCompound tag) implements ClientboundPacket, FieldBacked {

    public ClientboundBlockEntityDataPacket {
        Objects.requireNonNull(pos, "pos");
        Objects.requireNonNull(entityType, "entityType");
        Objects.requireNonNull(tag, "tag");
    }

    @Override
    public PacketType<ClientboundBlockEntityDataPacket> type() { return PacketTypes.Clientbound.BLOCK_ENTITY_DATA; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("pos", pos).with("type", entityType).with("tag", tag.isEmpty() ? Optional.empty() : Optional.of(tag)); }

    public static ClientboundBlockEntityDataPacket of(PacketStruct f) { return new ClientboundBlockEntityDataPacket((BlockPos) f.get("pos"), (String) f.get("type"), ((Optional<?>) f.get("tag")).map(t -> (NbtCompound) t).orElseGet(NbtCompound::new)); }
}
