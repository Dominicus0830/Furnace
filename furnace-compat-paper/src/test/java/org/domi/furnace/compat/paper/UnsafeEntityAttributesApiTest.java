package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attributable;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.craftbukkit.CraftServer;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** Paper UnsafeValues#hasDefaultEntityAttributes·getDefaultEntityAttributes(바닐라 1.21.1 DefaultAttributes 표). */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class UnsafeEntityAttributesApiTest {

    FurnaceTestServer server;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void livingTypesHaveDefaultsAndOthersDoNot() {
        var u = Bukkit.getUnsafe();
        assertTrue(u.hasDefaultEntityAttributes(NamespacedKey.minecraft("zombie")));
        assertTrue(u.hasDefaultEntityAttributes(NamespacedKey.minecraft("player")));
        assertTrue(u.hasDefaultEntityAttributes(NamespacedKey.minecraft("armor_stand")));
        assertFalse(u.hasDefaultEntityAttributes(NamespacedKey.minecraft("arrow")));
        // 레지스트리에 없는 키는 기본 종류(돼지)가 된다(Paper DefaultedRegistry)
        assertTrue(u.hasDefaultEntityAttributes(new NamespacedKey("nope", "nothing")));
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> u.getDefaultEntityAttributes(NamespacedKey.minecraft("arrow")));
        assertEquals("minecraft:arrow doesn't have default attributes", e.getMessage());
    }

    @Test
    void defaultsAreTheVanillaSupplierValuesAndCannotBeChanged() {
        Attributable zombie = Bukkit.getUnsafe().getDefaultEntityAttributes(NamespacedKey.minecraft("zombie"));
        AttributeInstance follow = zombie.getAttribute(Attribute.GENERIC_FOLLOW_RANGE);
        assertEquals(35.0, follow.getBaseValue());
        assertEquals(35.0, follow.getValue());
        assertEquals(32.0, follow.getDefaultValue());
        assertTrue(follow.getModifiers().isEmpty());
        assertEquals(0.0, zombie.getAttribute(Attribute.ZOMBIE_SPAWN_REINFORCEMENTS).getBaseValue());
        assertNull(zombie.getAttribute(Attribute.GENERIC_FLYING_SPEED));
        assertEquals(10.0, Bukkit.getUnsafe().getDefaultEntityAttributes(NamespacedKey.minecraft("pig")).getAttribute(Attribute.GENERIC_MAX_HEALTH).getValue());
        assertThrows(UnsupportedOperationException.class, () -> follow.setBaseValue(1));
        assertThrows(UnsupportedOperationException.class, () -> zombie.registerAttribute(Attribute.GENERIC_LUCK));
        assertThrows(UnsupportedOperationException.class,
                () -> follow.addModifier(new org.bukkit.attribute.AttributeModifier(NamespacedKey.minecraft("x"), 1, org.bukkit.attribute.AttributeModifier.Operation.ADD_NUMBER)));
    }
}
