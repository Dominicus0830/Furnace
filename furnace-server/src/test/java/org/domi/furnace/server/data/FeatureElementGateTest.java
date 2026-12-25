// 1.21.3 winter_drop: 기능을 끈 월드에서는 그 아이템·블록·엔티티가 명령 해석에 없는 것과 같고, 켠 월드에서는 있다.
package org.domi.furnace.server.data;

import static org.junit.jupiter.api.Assertions.*;

import org.domi.furnace.server.command.brigadier.StringReader;
import org.domi.furnace.server.command.brigadier.CommandSyntaxException;
import java.util.Set;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.ItemContextExtension;
import org.domi.furnace.server.command.arguments.ItemArgument;
import org.domi.furnace.server.command.arguments.EntityTypes;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.world.BlockRegistry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(ItemContextExtension.class)
class FeatureElementGateTest {

    @Test
    void exactlyTheWinterDropElementsAreOff() {
        FeatureFlags.install(Set.of(FeatureFlags.VANILLA));
        // 바닐라 1.21.3 의 requiredFeatures 로 세면 아이템 24·블록 24·엔티티 4
        assertEquals(24, ItemContext.regs().names("minecraft:item").stream().filter(id -> !FeatureFlags.elementEnabled(id.toString())).count());
        BlockRegistry blocks = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
        assertEquals(24, blocks.blockNames().stream().filter(id -> !FeatureFlags.elementEnabled(id)).count());
        assertEquals(4, EntityTypes.all().stream().filter(id -> !FeatureFlags.elementEnabled(id)).count());
    }

    @Test
    void itemArgumentFollowsTheWorldFeatures() throws Exception {
        try {
            FeatureFlags.install(Set.of(FeatureFlags.VANILLA));
            assertThrows(CommandSyntaxException.class, () -> ItemArgument.item().parse(new StringReader("pale_oak_planks")));
            assertNotNull(ItemArgument.item().parse(new StringReader("oak_planks")));
            FeatureFlags.install(Set.of(FeatureFlags.VANILLA, FeatureFlags.WINTER_DROP));
            assertNotNull(ItemArgument.item().parse(new StringReader("pale_oak_planks")));
        } finally {
            FeatureFlags.install(Set.of(FeatureFlags.VANILLA));
        }
    }
}
