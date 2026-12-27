// /enchant 성공 메시지의 이름: 번역 키(enchantment.<ns>.<path>)에 레벨을 붙인다. 최대 레벨 1 의 레벨 1 은 생략.
package org.domi.furnace.server.command.builtin;

import static org.junit.jupiter.api.Assertions.*;

import org.domi.furnace.server.loot.Enchantment;
import org.junit.jupiter.api.Test;

class EnchantFullNameTest {

    @Test
    void translationKeyAndLevel() {
        var sharpness = ItemCommands.fullName(Enchantment.VANILLA.get("minecraft:sharpness"), 2).toJson();
        assertTrue(sharpness.contains("enchantment.minecraft.sharpness") && sharpness.contains("enchantment.level.2"), sharpness);
        var mending = ItemCommands.fullName(Enchantment.VANILLA.get("minecraft:mending"), 1).toJson();
        assertTrue(mending.contains("enchantment.minecraft.mending") && !mending.contains("enchantment.level"), mending);
    }
}
