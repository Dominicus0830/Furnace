// 발전 과제 화면에서 열 탭을 고른다(이름은 "minecraft:story/root" 같은 최상위 과제). 비면 클라이언트가 알아서 고른다.
package org.domi.furnace.api.packet.clientbound;

import java.util.Objects;
import java.util.Optional;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundSelectAdvancementsTabPacket(Optional<String> tab) implements ClientboundPacket, FieldBacked {

    public ClientboundSelectAdvancementsTabPacket { Objects.requireNonNull(tab, "tab"); }

    @Override
    public PacketType<ClientboundSelectAdvancementsTabPacket> type() { return PacketTypes.Clientbound.SELECT_ADVANCEMENTS_TAB; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("tab", tab); }

    public static ClientboundSelectAdvancementsTabPacket of(PacketStruct f) { return new ClientboundSelectAdvancementsTabPacket(((Optional<?>) f.get("tab")).map(o -> (String) o)); }
}
