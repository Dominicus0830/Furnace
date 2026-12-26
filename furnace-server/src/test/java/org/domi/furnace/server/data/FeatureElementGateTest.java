// 1.21.4 에는 켜고 끄는 기능에 딸린 아이템·블록·엔티티가 없다(1.21.3 의 winter_drop 이 기본에 들어갔다).
package org.domi.furnace.server.data;

import static org.junit.jupiter.api.Assertions.*;

import org.domi.furnace.server.command.brigadier.StringReader;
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

    /** 1.21.4: 창백한 정원까지 바닐라 플래그라, 따로 켜야 하는 아이템·블록·엔티티가 없다. */
    @Test
    void nothingNeedsAnExtraFeature() throws Exception {
        FeatureFlags.install(Set.of(FeatureFlags.VANILLA));
        assertEquals(0, ItemContext.regs().names("minecraft:item").stream().filter(id -> !FeatureFlags.elementEnabled(id.toString())).count());
        BlockRegistry blocks = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
        assertEquals(0, blocks.blockNames().stream().filter(id -> !FeatureFlags.elementEnabled(id)).count());
        assertEquals(0, EntityTypes.all().stream().filter(id -> !FeatureFlags.elementEnabled(id)).count());
        assertNotNull(ItemArgument.item().parse(new StringReader("pale_oak_planks")));
    }
}
