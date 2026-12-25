// 클라이언트가 조합법에 관해 알아야 하는 것: 칸이 받는 아이템 묶음(item_sets)과 석재 절단기 목록.
// item_sets 항목은 {id, items: List<String>}, stonecutter_recipes 항목은 {input: List<String>(아이템 이름들 또는 "#태그" 하나),
// option_display: {type, …}(결과 칸 표시)}. 1.21.3 부터 조합법 자체는 책 패킷(recipe_book_add)이 싣는다.
// 같은 묶음 id 두 번·빈 재료는 보낼 때 코덱이 거절한다.
package org.domi.furnace.api.packet.clientbound;

import java.util.List;
import java.util.Objects;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundUpdateRecipesPacket(List<PacketStruct> itemSets, List<PacketStruct> stonecutterRecipes)
        implements ClientboundPacket, FieldBacked {

    public ClientboundUpdateRecipesPacket {
        itemSets = List.copyOf(Objects.requireNonNull(itemSets, "itemSets"));
        stonecutterRecipes = List.copyOf(Objects.requireNonNull(stonecutterRecipes, "stonecutterRecipes"));
    }

    @Override
    public PacketType<ClientboundUpdateRecipesPacket> type() { return PacketTypes.Clientbound.UPDATE_RECIPES; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("item_sets", itemSets).with("stonecutter_recipes", stonecutterRecipes); }

    @SuppressWarnings("unchecked")
    public static ClientboundUpdateRecipesPacket of(PacketStruct f) {
        return new ClientboundUpdateRecipesPacket((List<PacketStruct>) f.get("item_sets"), (List<PacketStruct>) f.get("stonecutter_recipes"));
    }
}
