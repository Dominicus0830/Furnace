// 플레이어 위치 동기화(순간이동). relative 에 든 축은 현재 값에 더하는 상대값이고 나머지는 절대값이다.
// 클라이언트는 같은 id 로 Confirm Teleportation 을 돌려보낸다.
package org.domi.furnace.api.packet.clientbound;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundPlayerPositionPacket(double x, double y, double z, double deltaX, double deltaY, double deltaZ,
                                              float yRot, float xRot, Set<Relative> relative, int id) implements ClientboundPacket, FieldBacked {

    /** 바닐라 Relative 와 같은 순서(비트 i = i 번째 상수). */
    public enum Relative { X, Y, Z, Y_ROT, X_ROT, DELTA_X, DELTA_Y, DELTA_Z, ROTATE_DELTA }

    public ClientboundPlayerPositionPacket {
        Objects.requireNonNull(relative, "relative");
        relative = Collections.unmodifiableSet(relative.isEmpty() ? EnumSet.noneOf(Relative.class) : EnumSet.copyOf(relative));
    }

    /** 속도를 0 으로 두는 이동. */
    public ClientboundPlayerPositionPacket(double x, double y, double z, float yRot, float xRot, Set<Relative> relative, int id) {
        this(x, y, z, 0, 0, 0, yRot, xRot, relative, id);
    }

    @Override
    public PacketType<ClientboundPlayerPositionPacket> type() { return PacketTypes.Clientbound.PLAYER_POSITION; }

    @Override
    public PacketStruct fields() {
        List<String> names = new ArrayList<>();
        for (Relative r : relative) names.add(r.name());
        return PacketStruct.of().with("id", id).with("x", x).with("y", y).with("z", z)
                .with("delta_x", deltaX).with("delta_y", deltaY).with("delta_z", deltaZ)
                .with("y_rot", yRot).with("x_rot", xRot).with("relatives", names);
    }

    public static ClientboundPlayerPositionPacket of(PacketStruct f) {
        Set<Relative> rel = EnumSet.noneOf(Relative.class);
        for (Object o : (List<?>) f.get("relatives")) rel.add(Relative.valueOf((String) o));
        return new ClientboundPlayerPositionPacket((Double) f.get("x"), (Double) f.get("y"), (Double) f.get("z"),
                (Double) f.get("delta_x"), (Double) f.get("delta_y"), (Double) f.get("delta_z"),
                (Float) f.get("y_rot"), (Float) f.get("x_rot"), rel, (Integer) f.get("id"));
    }
}
