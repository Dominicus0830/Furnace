// 전리품이 만드는 컴포넌트의 네트워크 인코딩이 바닐라 1.21.4 와 바이트 단위로 같은지.
// 기대값: 바닐라 ItemStack.OPTIONAL_STREAM_CODEC 으로 같은 아이템을 쓴 것(개수·아이템 번호 뒤의 부분). 마법이 둘 이상이면 바닐라 순서는
// 실행마다 달라(Holder 해시) 등록표 번호 순서로 적는다.
package org.domi.furnace.server.loot;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.junit.jupiter.api.Test;

class NetworkComponentsTest {

    private static final NetworkComponents NET = new NetworkComponents(new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));

    private static Map<String, Object> m(Object... kv) {
        Map<String, Object> out = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) out.put((String) kv[i], kv[i + 1]);
        return out;
    }

    private static void check(String item, int expectedId, String expectedHex, Object... patch) {
        LootStack s = new LootStack(item, 1);
        Map<String, Object> p = m(patch);
        for (var e : p.entrySet()) {
            if (e.getValue() == null) s.remove(e.getKey()); else s.patch().put(e.getKey(), e.getValue());
        }
        ItemStack is = NET.toItemStack(s);
        assertEquals(expectedId, is.itemId(), item);
        assertEquals(expectedHex, HexFormat.of().formatHex(is.patch().networkBytes()), item);
    }

    @Test
    void encodesLikeVanilla() {
        check("minecraft:iron_sword", 864, "020003250a022003270201",
                "minecraft:damage", 37,
                "minecraft:enchantments", m("levels", m("minecraft:sharpness", 3, "minecraft:unbreaking", 2)));
        check("minecraft:enchanted_book", 1165, "01002101160101",
                "minecraft:stored_enchantments", m("levels", m("minecraft:mending", 1)));
        check("minecraft:potion", 1048, "0100290112000000",
                "minecraft:potion_contents", m("potion", "minecraft:strong_slowness"));
        check("minecraft:suspicious_stew", 1244, "01002a020e7816a001",
                "minecraft:suspicious_stew_effects", List.of(m("id", "minecraft:blindness", "duration", 120), m("id", "minecraft:saturation")));
        check("minecraft:goat_horn", 1256, "01003204", "minecraft:instrument", "minecraft:feel_goat_horn");
        check("minecraft:ominous_bottle", 1384, "01003304", "minecraft:ominous_bottle_amplifier", 4);
        check("minecraft:map", 1152, "0100060a0800097472616e736c617465001a66696c6c65645f6d61702e6275726965645f747265617375726500",
                "minecraft:item_name", "{\"translate\":\"filled_map.buried_treasure\"}");
        check("minecraft:bee_nest", 1275, "01003f010b686f6e65795f6c6576656c0130", "minecraft:block_state", m("honey_level", "0"));
        check("minecraft:iron_chestplate", 896, "02012d0201010a011b04010d",
                "minecraft:trim", m("material", "minecraft:copper", "pattern", "minecraft:bolt"),
                "minecraft:enchantments", m("levels", m("minecraft:protection", 4)),
                "minecraft:attribute_modifiers", null);
    }
}
