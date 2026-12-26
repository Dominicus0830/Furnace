// 폭발. 부서질 칸 목록과 밀치기를 클라이언트에 알린다(서버가 블록을 실제로 부수는 일은 따로다).
// toBlow 는 폭발 중심 기준 ±127 안의 칸, knockback 은 플레이어 속도에 더할 값이다. 입자와 소리는 클라이언트가 스스로 고른다(1.20.1 와이어에 없다).
package org.domi.furnace.api.packet.clientbound;

import java.util.List;
import java.util.Objects;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.api.world.BlockPos;

public record ClientboundExplodePacket(double x, double y, double z, float power, List<BlockPos> toBlow, float knockbackX, float knockbackY, float knockbackZ)
        implements ClientboundPacket, FieldBacked {

    public ClientboundExplodePacket { toBlow = List.copyOf(Objects.requireNonNull(toBlow, "toBlow")); }

    @Override
    public PacketType<ClientboundExplodePacket> type() { return PacketTypes.Clientbound.EXPLODE; }

    @Override
    public PacketStruct fields() {
        return PacketStruct.of().with("x", x).with("y", y).with("z", z).with("power", power).with("to_blow", toBlow)
                .with("knockback_x", knockbackX).with("knockback_y", knockbackY).with("knockback_z", knockbackZ);
    }

    public static ClientboundExplodePacket of(PacketStruct f) {
        List<BlockPos> blow = ((List<?>) f.get("to_blow")).stream().map(o -> (BlockPos) o).toList();
        return new ClientboundExplodePacket((Double) f.get("x"), (Double) f.get("y"), (Double) f.get("z"), (Float) f.get("power"), blow,
                (Float) f.get("knockback_x"), (Float) f.get("knockback_y"), (Float) f.get("knockback_z"));
    }
}
