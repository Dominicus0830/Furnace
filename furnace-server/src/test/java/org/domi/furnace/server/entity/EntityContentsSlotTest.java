// /item·/loot 의 엔티티 전용 칸(바닐라 1.20.1 getSlot): 약탈자 가방 300..304, 액자·디스플레이 contents(0). 아이템 엔티티·화살·던진 아이템에는 칸이 없다.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import org.domi.furnace.server.command.ItemSlots;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class EntityContentsSlotTest {
    @BeforeAll
    static void install() { ContainerEntityParityTest.install(); }

    private static ItemStack item(String n, int c) { return ContainerEntityParityTest.item(n, c); }

    @Test
    void pillagerBackpackSlots() {
        var level = new ContainerEntityParityTest.Lvl();
        var p = new Pillager(level, level.nextEntityId());
        assertNull(ItemSlots.of(p, 305), "가방은 5칸");
        assertNotNull(ItemSlots.of(p, 98), "장비 칸은 그대로");
        assertTrue(ItemSlots.of(p, 304).set(item("minecraft:ender_pearl", 40)));
        assertEquals(40, ItemSlots.of(p, 304).get().count(), "SimpleContainer.setItem 은 용기의 최대 개수(64)로만 자른다");
    }

    /** LivingEntity.createEquipmentSlotAccess: 가슴·다리·발 칸은 그 칸에 입는 것만 받고, 머리와 두 손은 무엇이든 받는다. */
    @Test
    void armorSlotsTakeOnlyTheirArmor() {
        var level = new ContainerEntityParityTest.Lvl();
        var p = new Pillager(level, level.nextEntityId());
        assertFalse(ItemSlots.of(p, 102).set(item("minecraft:stone", 1)), "가슴에 돌");
        assertFalse(ItemSlots.of(p, 100).set(item("minecraft:iron_leggings", 1)), "발에 각반");
        assertTrue(ItemSlots.of(p, 102).set(item("minecraft:elytra", 1)));
        assertTrue(ItemSlots.of(p, 102).set(ItemStack.EMPTY));
        assertTrue(ItemSlots.of(p, 103).set(item("minecraft:stone", 1)), "머리에는 무엇이든");
        assertTrue(ItemSlots.of(p, 99).set(item("minecraft:stone", 1)));
    }

    @Test
    void itemFrameContentsKeepsOneAndWorksForGlow() {
        var level = new ContainerEntityParityTest.Lvl();
        var f = new ItemFrame(level, level.nextEntityId());
        var g = new GlowItemFrame(level, level.nextEntityId());
        assertTrue(ItemSlots.of(f, 0).set(item("minecraft:stone", 9)));
        assertEquals(1, f.getItem().count(), "액자는 1개만");
        assertTrue(ItemSlots.of(g, 0).set(item("minecraft:stone", 2)));
        assertFalse(g.getItem().isEmpty());
        assertNull(ItemSlots.of(f, 1));
    }

    @Test
    void itemDisplayContents() {
        var level = new ContainerEntityParityTest.Lvl();
        var d = new Display.ItemDisplay(level, level.nextEntityId());
        assertTrue(ItemSlots.of(d, 0).set(item("minecraft:stone", 9)));
        assertEquals(9, ItemSlots.of(d, 0).get().count(), "디스플레이는 개수를 줄이지 않는다");
    }

    /** Arrow.addEffect → updateColor: 물약과 더한 효과를 함께 센 색. 뿌린 물약 화살 아이템이 아니면 -1. */
    @Test
    void arrowColorFollowsContents() {
        var level = new ContainerEntityParityTest.Lvl();
        var a = new Arrow(level, level.nextEntityId());
        var slow = new org.domi.furnace.server.effect.MobEffectInstance(org.domi.furnace.server.effect.MobEffect.SLOWNESS, 600, 0);
        var poison = new org.domi.furnace.server.effect.MobEffectInstance(org.domi.furnace.server.effect.MobEffect.POISON, 100, 0);
        a.addEffect(slow);
        assertEquals(slow.effect().color(), a.color());
        a.addEffect(poison);
        assertEquals(org.domi.furnace.server.item.PotionItems.color(java.util.List.of(slow, poison)), a.color());
        a.setEffectsFromItem(ContainerEntityParityTest.item("minecraft:arrow", 1));
        assertEquals(-1, a.color(), "보통 화살");
        a.setEffectsFromItem(org.domi.furnace.server.item.TagItems.with(ContainerEntityParityTest.item("minecraft:tipped_arrow", 1),
                "{Potion:'minecraft:poison',CustomPotionColor:" + 0x112233 + "}"));
        assertEquals(0x112233, a.color(), "사용자 지정 색은 그대로");
    }
}
