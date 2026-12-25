// 제작대 창에 조합법 유령(반투명 재료)을 깐다. recipeDisplay 는 {type, …} 조합법 표시 구조체
// (예: {type: "minecraft:crafting_shapeless", ingredients: [...], result: {...}, crafting_station: {...}}).
package org.domi.furnace.api.packet.clientbound;

import java.util.Objects;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundPlaceGhostRecipePacket(int containerId, PacketStruct recipeDisplay) implements ClientboundPacket, FieldBacked {

    public ClientboundPlaceGhostRecipePacket { Objects.requireNonNull(recipeDisplay, "recipeDisplay"); }

    @Override
    public PacketType<ClientboundPlaceGhostRecipePacket> type() { return PacketTypes.Clientbound.PLACE_GHOST_RECIPE; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("container_id", containerId).with("recipe_display", recipeDisplay); }

    public static ClientboundPlaceGhostRecipePacket of(PacketStruct f) {
        return new ClientboundPlaceGhostRecipePacket((Integer) f.get("container_id"), (PacketStruct) f.get("recipe_display"));
    }
}
