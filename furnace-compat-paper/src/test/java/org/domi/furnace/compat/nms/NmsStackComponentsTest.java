package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** 손 ItemStack#getComponents·Item#components(12-05): 스택의 살아 있는 컴포넌트 지도와 종류 기본값. 기대값은 바닐라 1.21.1 Items. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NmsStackComponentsTest {

    FurnaceTestServer server;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(CraftServer.INSTANCE);
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void stackComponentsFollowTheStack() {
        ItemStack sword = new ItemStack(NmsItems.get("minecraft:diamond_sword"));
        var map = sword.getComponents();
        assertEquals(1561, map.get(DataComponents.MAX_DAMAGE));
        assertEquals(0, map.get(DataComponents.DAMAGE));
        assertTrue(map.keySet().contains(DataComponents.MAX_DAMAGE));
        assertFalse(map.keySet().contains(DataComponents.CUSTOM_NAME));
        sword.set(DataComponents.DAMAGE, 7);
        assertEquals(7, map.get(DataComponents.DAMAGE), "바닐라처럼 스택이 쥔 지도 — 나중 변경이 보인다");
        sword.remove(DataComponents.DAMAGE);
        assertNull(map.get(DataComponents.DAMAGE));
        assertFalse(map.keySet().contains(DataComponents.DAMAGE), "지운 종류는 키에도 없다");
    }

    @Test
    void emptyStacksHaveNoComponents() {
        assertNull(ItemStack.EMPTY.getComponents().get(DataComponents.MAX_STACK_SIZE));
        assertTrue(ItemStack.EMPTY.getComponents().keySet().isEmpty());
        ItemStack none = new ItemStack(NmsItems.get("minecraft:stone"), 0);
        assertTrue(none.getComponents().keySet().isEmpty(), "개수 0 도 바닐라 isEmpty → EMPTY");
    }

    @Test
    void itemPrototypeIsTheDefaultComponents() {
        var proto = NmsItems.get("minecraft:ender_pearl").components();
        assertEquals(16, proto.get(DataComponents.MAX_STACK_SIZE));
        assertNull(proto.get(DataComponents.MAX_DAMAGE));
        assertEquals(64, NmsItems.get("minecraft:air").components().get(DataComponents.MAX_STACK_SIZE), "공기도 기본 속성 값을 가진다");
    }

    @Test
    void holderConstructorAppliesThePatch() {
        var holder = net.minecraft.core.registries.BuiltInRegistries.ITEM.wrapAsHolder(NmsItems.get("minecraft:diamond_sword"));
        ItemStack s = new ItemStack(holder, 2, new ItemStack(NmsItems.get("minecraft:diamond_sword")).getComponentsPatch());
        assertEquals(2, s.getCount());
        assertEquals(net.minecraft.core.component.DataComponentPatch.EMPTY, s.getComponentsPatch());
    }

    @Test
    void itemEnchantmentsHaveTheVanillaShape() {
        var e = net.minecraft.world.item.enchantment.ItemEnchantments.fromFurnace(
                new org.domi.furnace.api.item.ItemEnchantments(java.util.Map.of("minecraft:sharpness", 3, "minecraft:unbreaking", 1), false));
        assertFalse(e.showInTooltip);
        var sharp = e.keySet().iterator().next();
        assertEquals("minecraft:sharpness", sharp.getRegisteredName(), "바닐라 ENCHANTMENT_ORDER — 등록 이름순");
        assertEquals(3, e.getLevel(sharp));
        var m = new net.minecraft.world.item.enchantment.ItemEnchantments.Mutable(e);
        m.upgrade(sharp, 2);
        assertEquals(3, m.getLevel(sharp), "upgrade 는 더 높을 때만");
        m.upgrade(sharp, 300);
        assertEquals(255, m.getLevel(sharp));
        m.set(sharp, 0);
        var out = m.toImmutable();
        assertEquals(1, out.size());
        assertFalse(out.showInTooltip);
        org.junit.jupiter.api.Assertions.assertNotEquals(e, out);
    }
}
