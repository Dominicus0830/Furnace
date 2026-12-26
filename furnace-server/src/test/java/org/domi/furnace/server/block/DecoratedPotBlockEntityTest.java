// 장식 항아리 시험(1.20.1): 조각 저장 왕복. 드롭(금 간 것은 조각)은 BlockEntityLootTest.
package org.domi.furnace.server.block;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.domi.furnace.server.block.entity.DecoratedPotBlockEntity;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class DecoratedPotBlockEntityTest {

    @BeforeAll
    static void install() { ItemContext.install(new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt"))); }

    static final Pos POS = new Pos(1, -60, 1);

    @Test
    void holdsNoItemsAndAlwaysWritesSherds() {
        var be = new DecoratedPotBlockEntity(POS, B.defaultState("minecraft:decorated_pot"));
        var list = (org.domi.furnace.server.net.io.nbt.NbtList) be.saveWithoutMetadata().tags().get("sherds");
        assertEquals(List.of("minecraft:brick", "minecraft:brick", "minecraft:brick", "minecraft:brick"), list.items(), "장식이 없어도 쓴다");
        be.setSherds(List.of("minecraft:skull_pottery_sherd", "minecraft:no_such", "minecraft:brick"));
        var back = new DecoratedPotBlockEntity(POS, B.defaultState("minecraft:decorated_pot"));
        back.load(be.saveWithoutMetadata());
        assertArrayEquals(new String[] {"minecraft:skull_pottery_sherd", "minecraft:air", "minecraft:brick", "minecraft:brick"}, back.sherds);
    }
}
