// 서버 레시피 전체(클라이언트 레시피 책·재료 표시용). 레시피 종류마다 모양이 달라 항목은 {id, type, …종류별 필드} 구조체로 둔다.
// 같은 id 두 번·크기와 재료 수 불일치·빈 결과 같은 틀린 레시피는 보낼 때 코덱이 거절한다.
package org.domi.furnace.api.packet.clientbound;

import java.util.List;
import java.util.Objects;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundUpdateRecipesPacket(List<PacketStruct> recipes) implements ClientboundPacket, FieldBacked {

    public ClientboundUpdateRecipesPacket { recipes = List.copyOf(Objects.requireNonNull(recipes, "recipes")); }

    @Override
    public PacketType<ClientboundUpdateRecipesPacket> type() { return PacketTypes.Clientbound.UPDATE_RECIPES; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("recipes", recipes); }

    @SuppressWarnings("unchecked")
    public static ClientboundUpdateRecipesPacket of(PacketStruct f) { return new ClientboundUpdateRecipesPacket((List<PacketStruct>) f.get("recipes")); }
}
