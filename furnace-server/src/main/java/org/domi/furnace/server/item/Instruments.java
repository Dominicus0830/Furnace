// 염소 뿔 아이템의 악기(바닐라 1.20.1 InstrumentItem): 태그 "instrument" 의 이름, 없으면 그 아이템 악기 태그의 첫 악기.
package org.domi.furnace.server.item;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.entity.ItemStack;

@VanillaPort("net.minecraft.world.item.InstrumentItem")
public final class Instruments {
    private Instruments() {}

    private static final String REGISTRY = "minecraft:instrument", GOAT_HORNS = "minecraft:goat_horns";

    /** getInstrument: 악기 이름(이름은 적혔는데 모르는 악기면 null). */
    public static String of(ItemStack s) {
        if (s.tag().get("instrument") instanceof String name) {
            ResourceId id = ResourceId.tryParse(name);
            if (id != null) return ItemContext.id(REGISTRY, id.toString()) == null ? null : id.toString();
        }
        if (!ItemContext.hasTag(REGISTRY, GOAT_HORNS)) return null;
        int[] ids = ItemContext.tagEntries(REGISTRY, GOAT_HORNS);
        return ids.length == 0 ? null : ItemContext.name(REGISTRY, ids[0]);
    }

    /** setSoundVariantId. */
    public static ItemStack with(ItemStack s, String instrument) { return s.edit(t -> t.putString("instrument", instrument)); }
}
