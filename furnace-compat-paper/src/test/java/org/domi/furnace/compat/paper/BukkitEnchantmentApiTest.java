package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Set;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Paper CraftEnchantment 의 values·옛 이름·표시 이름·번역 키·거래·발견 태그·적용 칸. */
class BukkitEnchantmentApiTest {

    @TempDir
    java.nio.file.Path tmp;

    /** 시험 서버에는 바닐라 데이터 팩이 없다 — 시험에 쓰는 정의만 작은 팩으로 건다(설명·최대 레벨·칸). 태그는 서버에 든 1.21.1 태그. */
    private void installDefinitions() throws Exception {
        String[][] defs = {{"sharpness", "5", "mainhand"}, {"mending", "1", "any"}, {"binding_curse", "1", "armor"}, {"protection", "4", "armor"}};
        for (String[] d : defs) {
            var f = tmp.resolve("pack/data/minecraft/enchantment/" + d[0] + ".json");
            java.nio.file.Files.createDirectories(f.getParent());
            java.nio.file.Files.writeString(f, "{\"description\":{\"translate\":\"enchantment.minecraft." + d[0] + "\"},\"supported_items\":\"#minecraft:enchantable/weapon\","
                    + "\"weight\":1,\"max_level\":" + d[1] + ",\"min_cost\":{\"base\":1,\"per_level_above_first\":1},"
                    + "\"max_cost\":{\"base\":2,\"per_level_above_first\":1},\"anvil_cost\":1,\"slots\":[\"" + d[2] + "\"]}");
        }
        var rm = new org.domi.furnace.server.data.ResourceManager(
                java.util.List.of(new org.domi.furnace.server.data.PackResources.PathPack("pack", tmp.resolve("pack"))), java.util.List.of());
        org.domi.furnace.server.data.DynamicRegistries.install(org.domi.furnace.server.data.DynamicRegistries.load(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + org.domi.furnace.api.GameVersion.RESOURCE_TAG + ".txt"), rm,
                java.util.List.of()));
    }

    @org.junit.jupiter.api.AfterEach
    void reset() { org.domi.furnace.server.data.DynamicRegistries.install(null); }

    @Test
    void enchantmentsLookLikePaper() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            installDefinitions();
            Enchantment[] all = Enchantment.values();
            assertEquals(42, all.length);
            assertSame(Enchantment.AQUA_AFFINITY, all[0], "레지스트리(키) 순");
            assertEquals("DAMAGE_ALL", Enchantment.SHARPNESS.getName());
            assertEquals("LOOT_BONUS_BLOCKS", Enchantment.FORTUNE.getName());
            assertEquals("MENDING", Enchantment.MENDING.getName());

            assertEquals("enchantment.minecraft.sharpness", Enchantment.SHARPNESS.translationKey());
            assertEquals(Component.translatable("enchantment.minecraft.sharpness"), Enchantment.SHARPNESS.description());
            assertEquals(Component.translatable("enchantment.minecraft.sharpness").color(NamedTextColor.GRAY)
                    .append(Component.text(" ")).append(Component.translatable("enchantment.level.5")), Enchantment.SHARPNESS.displayName(5));
            assertEquals(Component.translatable("enchantment.minecraft.sharpness").color(NamedTextColor.GRAY)
                    .append(Component.text(" ")).append(Component.translatable("enchantment.level.1")), Enchantment.SHARPNESS.displayName(1),
                    "최대 레벨이 1 이 아니면 1 레벨도 붙인다");
            assertEquals(Component.translatable("enchantment.minecraft.mending").color(NamedTextColor.GRAY), Enchantment.MENDING.displayName(1));
            assertEquals(NamedTextColor.RED, Enchantment.BINDING_CURSE.displayName(1).color(), "저주는 빨강");

            assertTrue(Enchantment.SHARPNESS.isTradeable());
            assertTrue(Enchantment.SHARPNESS.isDiscoverable());
            assertFalse(Enchantment.SOUL_SPEED.isTradeable());
            assertEquals(Set.of(EquipmentSlotGroup.MAINHAND), Enchantment.SHARPNESS.getActiveSlotGroups());
            assertEquals(Set.of(EquipmentSlotGroup.ARMOR), Enchantment.PROTECTION.getActiveSlotGroups());
            assertEquals(Set.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.BODY),
                    Enchantment.PROTECTION.getActiveSlots());
        }
    }
}
