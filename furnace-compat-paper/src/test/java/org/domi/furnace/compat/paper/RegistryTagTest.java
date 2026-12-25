package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.TypedKey;
import io.papermc.paper.registry.tag.TagKey;
import java.util.NoSuchElementException;
import net.kyori.adventure.key.Key;
import org.bukkit.Registry;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;

/** Registry#hasTag·getTag(TagKey): Paper 처럼 서버 레지스트리 태그를 읽는다. */
class RegistryTagTest {

    @Test
    void readsServerTags() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            var access = RegistryAccess.registryAccess();
            var items = access.getRegistry(RegistryKey.ITEM);
            var planks = TagKey.create(RegistryKey.ITEM, Key.key("minecraft:planks"));
            assertTrue(items.hasTag(planks));
            assertTrue(items.getTag(planks).contains(TypedKey.create(RegistryKey.ITEM, Key.key("minecraft:oak_planks"))));
            var missing = TagKey.create(RegistryKey.ITEM, Key.key("minecraft:no_such_tag"));
            assertFalse(items.hasTag(missing));
            assertThrows(NoSuchElementException.class, () -> items.getTag(missing));

            var enchantments = access.getRegistry(RegistryKey.ENCHANTMENT);
            var curses = TagKey.create(RegistryKey.ENCHANTMENT, Key.key("minecraft:curse"));
            assertTrue(enchantments.hasTag(curses));
            assertEquals(2, enchantments.getTag(curses).size());

            var skeletons = TagKey.create(RegistryKey.ENTITY_TYPE, Key.key("minecraft:skeletons"));
            assertTrue(Registry.ENTITY_TYPE.getTag(skeletons).size() > 0);
            // 1.21.3 Paper 의 속성 레지스트리는 CraftRegistry 라 없는 태그는 false 다(1.21.1 의 SimpleRegistry 는 UOE).
            assertFalse(Registry.ATTRIBUTE.hasTag(TagKey.create(RegistryKey.ATTRIBUTE, Key.key("minecraft:x"))));
        }
    }
}
