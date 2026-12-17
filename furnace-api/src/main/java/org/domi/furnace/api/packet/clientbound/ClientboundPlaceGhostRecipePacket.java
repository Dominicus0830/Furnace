// 제작대 창에 레시피 유령(반투명 재료)을 깐다. recipe 는 레시피 이름("minecraft:oak_planks").
package org.domi.furnace.api.packet.clientbound;

import java.util.Objects;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundPlaceGhostRecipePacket(int containerId, String recipe) implements ClientboundPacket, FieldBacked {

    public ClientboundPlaceGhostRecipePacket { Objects.requireNonNull(recipe, "recipe"); }

    @Override
    public PacketType<ClientboundPlaceGhostRecipePacket> type() { return PacketTypes.Clientbound.PLACE_GHOST_RECIPE; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("container_id", containerId).with("recipe", recipe); }

    public static ClientboundPlaceGhostRecipePacket of(PacketStruct f) { return new ClientboundPlaceGhostRecipePacket((Integer) f.get("container_id"), (String) f.get("recipe")); }
}
